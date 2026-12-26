-- recon: a scouting drone and its base station.   recon drone | recon base | recon door | help recon
-- The drone needs: this computer, 3 rotation speed controllers (left, right, lift), a plane radar, an ender modem.
-- Optional: a redstone relay that regulates the burner of an airship, optical sensors, a map of the ground (from the base).
local VERSION = "2"
local args = { ... }
local CONF = "recon.cfg"

local function load(name, default)
  if not fs.exists(name) then return default end
  local f = fs.open(name, "r"); local t = textutils.unserialize(f.readAll()); f.close()
  return t or default
end
local function save(name, t)
  local f = fs.open(name .. ".tmp", "w")
  if not f then return end                                     -- the computer is full: carry on without saving
  local ok = pcall(f.write, textutils.serialize(t)); pcall(f.close)
  if ok then fs.delete(name); fs.move(name .. ".tmp", name) else fs.delete(name .. ".tmp") end
end
local function round(n) return math.floor(n + 0.5) end
local function ask(text, default)
  write(text .. (default and " [" .. default .. "]" or "") .. ": ")
  local a = read(); if a == "" and default then return default end
  return a
end
local function modem()
  local best
  peripheral.find("modem", function(n, m) if m.isWireless() and (not best or not best.ender) then best = m end end)
  return best
end
-- The password picks the channel and has to be right as well, so two groups don't hear each other.
local function channel(pass)
  local h = 5381
  for i = 1, #pass do h = (h * 33 + pass:byte(i)) % 60000 end
  return h + 1000
end
-- The ground: "map.heights" holds the highest block of every 32 x 32 square, one byte each: (height + 64) / 2, 0 = not known.
local function loadGround()
  if not fs.exists("map.heights") then return end
  local f = fs.open("map.heights", "rb"); local raw = f.readAll(); f.close()
  local x0, z0, cell, w, h, at = raw:match("^reconmap (%-?%d+) (%-?%d+) (%d+) (%d+) (%d+)\n()")
  if not at then return end
  x0, z0, cell, w, h = tonumber(x0), tonumber(z0), tonumber(cell), tonumber(w), tonumber(h)
  if #raw < at - 1 + w * h then return end
  local sum = 0
  for i = at, #raw, 97 do sum = (sum * 31 + raw:byte(i)) % 1000003 end
  local g = { raw = raw, id = #raw .. "." .. sum, highestOfAll = 0 }
  function g.at(x, z)
    local cx, cz = math.floor((x - x0) / cell), math.floor((z - z0) / cell)
    if cx < 0 or cz < 0 or cx >= w or cz >= h then return end
    local b = raw:byte(at + cz * w + cx)
    if b > 0 then return b * 2 - 64 end
  end
  -- also what is beside it, because nothing flies exactly on the line
  function g.near(x, z, r)
    r = r or 14
    local best = r > 16 and g.at(x, z) or nil
    for dx = -r, r, 2 * r do for dz = -r, r, 2 * r do local n = g.at(x + dx, z + dz); if n and (not best or n > best) then best = n end end end
    return best
  end
  return g
end
local function autostart(mode)
  local f = fs.open("startup.lua", "w"); f.write('shell.run("recon", "' .. mode .. '")\n'); f.close()
end

------------------------------------------------------------------------------------------- the drone
local function drone()
  local conf = load(CONF)
  if not conf or conf.mode ~= "drone" then
    term.clear(); term.setCursorPos(1, 1)
    print("RECON DRONE - first start")
    conf = { mode = "drone", name = ask("Name of this drone", "Drone " .. os.getComputerID()), pass = ask("Password (same as the base)"),
      levitite = tonumber(ask("How many Levitite does it have (0 = it has a balloon)", "0")) or 0 }
    save(CONF, conf); autostart("drone")
  end
  if not sublevel or not sublevel.isInPlotGrid() then
    if fs.exists("recon.state") then fs.delete("recon.state") end      -- it was taken apart: the next place it is put together is its home
    print("On the ground. Glue the drone together, then hold right click on its Physics Assembler and push the mouse up. It stays on the ground until it gets an order.")
    return
  end
  local radio, ch = modem(), channel(conf.pass)
  if not radio then print("No ender modem on this computer.") return end
  radio.open(ch)

  local st = load("recon.state", { task = "hover" })
  local function pose()
    -- every question costs a tick: all three at the same time
    local p, v, w
    parallel.waitForAll(function() p = sublevel.getLogicalPose() end, function() v = sublevel.getLinearVelocity() end, function() w = sublevel.getAngularVelocity() end)
    local f = p.orientation * vector.new(0, 0, -1)
    return p.position, math.atan2(f.x, -f.z), v, w, p.orientation * vector.new(0, 1, 0)
  end
  local function forward(yaw) return math.sin(yaw), -math.cos(yaw) end
  local pos = pose()
  -- idle: on the ground, burner and propellers off, until the first order
  if not st.home then st.home = { x = pos.x, y = pos.y, z = pos.z }; st.idle, st.parked = conf.levitite == 0, true; save("recon.state", st) end
  if not st.y then st.y = pos.y end

  -- Motors: three speed controllers, each with an engine and a propeller. Which one does what is found out by trying
  -- them once, so it doesn't matter how they were placed. A propeller at r rpm that already moves through the air at
  -- v blocks a second pushes with r - 10 v, so the speed for a wanted push can be worked out.
  local function limit(n, m, k) if k then return math.max(m, math.min(k, n)) end return math.max(-m, math.min(m, n)) end
  local shifts = {}
  peripheral.find("Create_RotationSpeedController", function(n, p) shifts[#shifts + 1] = { name = n, p = p, sign = 1 } end)
  -- The one behind comes first: in our design that is the lift, which then holds the height while the others are tried.
  table.sort(shifts, function(x, y) if (x.name == "back") ~= (y.name == "back") then return x.name == "back" end return x.name < y.name end)
  local jobs                                                  -- in flight: every change of speed costs a tick, so all of them at the same time
  local function rpm(m, r)
    r = math.max(-256, math.min(256, r))
    local step = math.abs(r) < 24 and 2 or math.abs(r) < 72 and 4 or 8                    -- fine steps to stay in one place, few changes in flight
    r = r >= 0 and math.floor(r / step + 0.5) * step or -math.floor(-r / step + 0.5) * step
    if m.rpm == r then return end
    m.rpm = r
    if jobs then jobs[#jobs + 1] = function() m.p.setTargetSpeed(r * m.sign) end else m.p.setTargetSpeed(r * m.sign) end
  end
  local air = 1  -- propellers push less in thin air
  -- "props": how many propellers hang on this controller (found out in learn)
  local function push(m, force, speed) force = force / air / (m.props or 1); rpm(m, math.abs(force) < 0.6 and math.abs(speed) < 0.1 and 0 or force + 10 * speed) end
  local function pushes(m, speed) return limit((m.rpm or 0) - 10 * speed, -256, 256) * air * (m.props or 1) end
  local function allStop() for _, m in ipairs(shifts) do m.rpm = nil; rpm(m, 0) end end
  local motors = {}
  if #shifts < 3 then print("Found " .. #shifts .. " rotation speed controllers next to the computer, need 3 (left, right and lift).") return end
  local LEVITITE = conf.levitite or 4
  -- Weight, and how hard it is to turn, decide how much push everything needs.
  local mass = sublevel.getMass()
  local turning = 0
  pcall(function() local t = sublevel.getInertiaTensor(); turning = t[0] and t[1][1] or t[2][2] end)
  if type(turning) ~= "number" or turning < 50 then turning = mass * 3 end

  -- The burner of an airship (a redstone relay beside it): "heat" is the level it needs at sea level. Higher up the air is
  -- thinner and it has to burn more, so the level is heat / air. It is found out while flying: when the propeller has to push
  -- up all the time, the burner gets more. In between two levels it switches back and forth.
  local relay, heat, level, rest, nextHeat = peripheral.find("redstone_relay"), st.heat, nil, 0, 0
  local function burner(l)
    l = limit(l, 0, 15)
    -- only the side of the burner (behind the relay in our designs): a signal on the others also reaches a dispenser under the relay
    if relay and l ~= level then level = l; for _, side in ipairs(st.allSides and { "front", "back", "left", "right" } or { "back" }) do relay.setAnalogOutput(side, l) end end
  end
  local function airAt(p, up) return aero and math.max(0.1, aero.getAirPressure(vector.new(p.x, p.y + (up or 0), p.z))) or 1 end

  -- Climbing speed. What pulls the drone up or down besides the propeller (balloon, weight, drag) is measured all the time from
  -- how it really moves, and the propeller pushes against that.
  local other, lastV, lastT = 0, nil, nil
  local function climb(vy, v, p)
    local now = os.clock()
    local m = motors.lift
    if lastV and now > lastT then
      local did = pushes(m, lastV)
      other = other + (mass * (v.y - lastV) / (now - lastT) - did - other) * 0.2
      other = limit(other, -400, 400)
    end
    local dt = limit(now - (lastT or now), 0, 0.5)
    lastV, lastT = v.y, now
    local force = 0.9 * mass * (vy - v.y) - other
    local most = math.max(20, (250 - 10 * math.abs(v.y)) * air)
    push(m, limit(force, -most, most), v.y)
    if relay and heat then
      -- learn it while hovering; on the way up or down only very slowly
      local calm = math.abs(vy) < 0.8 and math.abs(v.y) < 1
      -- the propeller holds back a climb or a descent: clearly too much or too little fire
      local against = math.abs(vy) > 1.5 and math.abs(v.y) > 1.5 and vy * v.y > 0 and force * vy < 0
      -- (not on the ground and not while landing: that would teach it too little)
      if not st.parked and st.task ~= "land" then heat = limit(heat + limit(force, -most, most) / 250 * dt / (calm and 6 or against and 10 or 60), 0, 15 * air); st.heat = heat end
      if now >= nextHeat then
        nextHeat = now + 0.5
        local want = limit(heat * (1 + 0.015 * vy) / airAt(p, limit(v.y * 4, -20, 20)), 0, 15) + rest
        local l = math.floor(want + 0.5); rest = limit(want - l, -1, 1); burner(l)
      end
    end
  end
  -- Waits, and stays at the same height meanwhile once the lift propeller is known.
  local function pause(t)
    for _ = 1, math.floor(t * 10 + 0.5) do
      if motors.lift then local p, _, v = pose(); air = airAt(p); climb(0, v, p) end
      sleep(0.1)
    end
  end
  local ok, note
  local function learn()
    motors, other, lastV = {}, 0, nil
    -- In the middle of a flight (the server or this program was started again): the motors are still the same ones.
    local p = pose()
    local function known()
      local found = {}
      for _, m in ipairs(shifts) do local k = st.motors and st.motors[m.name]; if k then m.sign, m.props, m.arm = k.sign, k.props, k.arm; found[k.role] = m end end
      if found.lift and found.left and found.right then motors = found; return true end
    end
    if (not relay or heat) and (math.abs(p.x - st.home.x) + math.abs(p.z - st.home.z) > 12 or p.y > st.home.y + 12) and known() then return true end
    allStop(); sleep(1)
    -- A balloon first has to fill. Wait until it is off the ground (or until nothing happens: then it hovers already).
    local from = pose()
    if relay then
      -- With the burner set to 225 every level carries 22.5 (at sea level). Start well below that, it may be set higher.
      local full
      local l = math.max(1, (heat and 0.8 * heat or 0.5 * mass / 22.5) / airAt(from))
      while true do
        burner(math.floor(l)); sleep(0.5)
        local p, _, v = pose()
        if (p - from):length() > 0.2 or v.y > 0.2 then break end
        note = "filling the balloon, burner " .. math.floor(l); l = math.min(15, l + 0.1)
        if l == 15 and not st.allSides then full = (full or 0) + 1; if full > 40 then st.allSides, level = true, nil end end    -- the burner is somewhere else
      end
      note = "testing the motors"; heat = limit(l - 0.9, 0, 15) * airAt(from); burner(math.floor(limit(l - 0.9, 0, 15) + 0.5)); st.heat = heat
      -- tested on an earlier flight and nothing was built on since
      if st.weight and math.abs(mass / st.weight - 1) < 0.03 and known() then return true end
      -- The hot air comes about 5 seconds late: less of it until the drone no longer climbs by itself.
      local calm = 0
      for i = 1, 80 do
        sleep(0.25); local p, _, v = pose(); air = airAt(p)
        heat = limit(heat - limit(v.y, -2, 2) * 0.03 * air, 0.3 * heat, 15 * air)
        burner(math.floor(heat / air - limit(v.y, -3, 3) + 0.5))
        calm = math.abs(v.y) < 0.5 and p.y > from.y + 1.5 and calm + 1 or 0
        if calm > 6 then break end
      end
      st.heat = heat
    end
    for _ = 1, relay and 0 or 40 do
      local p, _, v = pose()
      if LEVITITE > 0 or (p - from):length() > 0.7 or v:length() > 1 then break end
      sleep(0.5)
    end
    for _, m in ipairs(shifts) do
      m.sign = 1
      -- Forward, back, back, forward: so it ends where it began. The difference is the propeller; what stays the same is the balloon or the wind.
      local _, yaw, v0, w0 = pose()
      local dv, dw, before, took
      local steady, power = true, 16
      -- gently first, so that a strong drone stays where it is; if that does nothing, harder
      for try = 1, 4 do
        if try == 3 then
          if steady and math.abs(dv.y) + math.sqrt(dv.x * dv.x + dv.z * dv.z) > 0.3 then break end
          power, before, steady = 64, nil, true
        end
        local t, way = os.clock(), try % 2 == 1 and 1 or -1
        rpm(m, power * way); pause(0.7)
        local _, _, v1, w1 = pose(); rpm(m, -power * way); pause(0.7)
        local _, _, v2, w2 = pose()
        dv, dw = ((v1 - v0) - (v2 - v1)) * way, ((w1 - w0) - (w2 - w1)) * way
        took = (os.clock() - t) / 2
        if before and before:dot(dv) <= 0 then steady = false end
        before, v0, w0 = dv, v2, w2
      end
      rpm(m, 0)
      local fx, fz = forward(yaw)
      local up, ahead, turn = dv.y / 2, (dv.x * fx + dv.z * fz) / 2, dw.y / 2
      local flip
      took = took * power / 64
      if not steady or math.abs(up) + math.abs(ahead) < 0.05 then -- no engine power, or it was just leaving the ground
      elseif math.abs(up) > math.abs(ahead) then motors.lift = m; flip = up < 0
      else
        flip = ahead < 0
        -- pushing forward on the right side turns the nose left (a positive turn around the up axis)
        if (turn > 0) == (ahead > 0) then motors.right = m else motors.left = m end
        -- from what 64 rpm (or less, for less time) did in that time: how strong, and how far out (almost half is lost while they spin up)
        m.strong, m.turns = math.abs(ahead) * mass / (35 * took * air), math.abs(turn) * turning / (35 * took * air)
      end
      if flip then m.sign = -1 end
      m.rpm = nil; rpm(m, 0); pause(0.4)
    end
    if motors.lift and motors.left and motors.right then
      local l, r = motors.left, motors.right
      l.props = limit(math.floor((l.strong + r.strong) / 2 + 0.5), 1, 6); r.props = l.props
      l.arm = limit((l.turns + r.turns) / 2 / l.props, 1, 6); r.arm = l.arm
      st.motors, st.weight = {}, mass
      for role, m in pairs(motors) do st.motors[m.name] = { role = role, sign = m.sign, props = m.props, arm = m.arm } end
      save("recon.state", st)
      return true
    end
    allStop()
    return false
  end
  ok, note = false, "testing motors"
  print(conf.name .. ": testing motors...")

  local radar = peripheral.find("create_radar:plane_radar")
  local seen = {}
  local function send(t) t.recon = VERSION; t.pass = conf.pass; t.from = conf.name; radio.transmit(ch, ch, t) end

  local function dead()
    for _, m in ipairs(shifts) do if (m.rpm or 0) ~= 0 and m.p.getSpeed() == 0 then return true end end
  end

  local function wrap(a) return (a + math.pi) % (2 * math.pi) - math.pi end
  local ground = loadGround()
  local CLEAR, RISE = 20, 4                                   -- blocks above the ground at least; climbing speed to plan with
  local function ceiling() return conf.ceiling or relay and 348 or LEVITITE > 0 and 250 or 178 end
  -- The way around mountains that are too high: straight if that works, otherwise from square to square on the map of the ground.
  local function free(x, z) local h = ground.near(x, z, 30); return not h or h + CLEAR <= ceiling() end
  local function clear(x1, z1, x2, z2)
    local d = math.sqrt((x2 - x1) ^ 2 + (z2 - z1) ^ 2)
    for s = 32, d - 8, 16 do if not free(x1 + (x2 - x1) * s / d, z1 + (z2 - z1) * s / d) then return false end end
    return true
  end
  local function around(x1, z1, x2, z2)
    if not ground or clear(x1, z1, x2, z2) then return {} end
    local S = 32
    local sx, sz, tx, tz = math.floor(x1 / S), math.floor(z1 / S), math.floor(x2 / S), math.floor(z2 / S)
    local key = function(x, z) return (x + 4096) * 8192 + z + 4096 end
    local far = function(x, z) local a, b = math.abs(x - tx), math.abs(z - tz); return math.max(a, b) + 0.414 * math.min(a, b) end
    local cost, from, done, heap = { [key(sx, sz)] = 0 }, {}, {}, {}
    local function add(f, x, z)
      local i = #heap + 1; heap[i] = { f, x, z }
      while i > 1 do local p = math.floor(i / 2); if heap[p][1] <= heap[i][1] then break end heap[p], heap[i] = heap[i], heap[p]; i = p end
    end
    local function take()
      local top, last = heap[1], table.remove(heap)
      if #heap > 0 then
        heap[1] = last; local i = 1
        while true do
          local c = i * 2; if c > #heap then break end
          if heap[c + 1] and heap[c + 1][1] < heap[c][1] then c = c + 1 end
          if heap[i][1] <= heap[c][1] then break end
          heap[c], heap[i] = heap[i], heap[c]; i = c
        end
      end
      return top
    end
    add(far(sx, sz), sx, sz)
    local best, bestFar, n = key(sx, sz), far(sx, sz), 0
    while #heap > 0 and n < 30000 do
      local q = take(); local x, z = q[2], q[3]; local k = key(x, z)
      if not done[k] then
        done[k] = true; n = n + 1
        if n % 1500 == 0 then sleep(0) end
        local f = far(x, z)
        if f < bestFar then best, bestFar = k, f end
        if f == 0 then break end
        for dx = -1, 1 do for dz = -1, 1 do
          if (dx ~= 0 or dz ~= 0) and free((x + dx + 0.5) * S, (z + dz + 0.5) * S)
            and (dx == 0 or dz == 0 or free((x + dx + 0.5) * S, (z + 0.5) * S) and free((x + 0.5) * S, (z + dz + 0.5) * S)) then
            local nk, c = key(x + dx, z + dz), cost[k] + (dx ~= 0 and dz ~= 0 and 1.414 or 1)
            if not cost[nk] or c < cost[nk] then cost[nk] = c; from[nk] = k; add(c + far(x + dx, z + dz), x + dx, z + dz) end
          end
        end end
      end
    end
    local way, k = {}, best
    while k and k ~= key(sx, sz) do table.insert(way, 1, { x = (math.floor(k / 8192) - 4096 + 0.5) * S, z = (k % 8192 - 4096 + 0.5) * S, via = true }); k = from[k] end
    -- leave out every corner that isn't needed
    local short, px, pz, i = {}, x1, z1, 1
    while i <= #way do
      local j = #way
      while j > i and not clear(px, pz, way[j].x, way[j].z) do j = j - 1 end
      short[#short + 1] = way[j]; px, pz = way[j].x, way[j].z; i = j + 1
    end
    if bestFar > 0 then short.short = true
    elseif #short > 0 then
      -- the last square is the target itself, unless the straight line to it from the corner before is not free
      local o = short[#short - 1] or { x = x1, z = z1 }
      if clear(o.x, o.z, x2, z2) then short[#short] = nil end
    end
    return short
  end
  -- A route with the ways around put in between.
  local function detour(points, loop)
    local p = pose(); local x, z, t = p.x, p.z, {}
    -- a point on a summit that is too high moves along the route until it is free
    local list = {}
    for i, q in ipairs(points) do
      list[i] = q
      if ground and not free(q.x, q.z) then
        for r = 32, 640, 32 do
          for _, o in ipairs { points[i + 1] or false, points[i - 1] or i == 1 and p or false } do
            if o and list[i] == q then
              local d = math.sqrt((o.x - q.x) ^ 2 + (o.z - q.z) ^ 2)
              if r < d then local c = { x = q.x + (o.x - q.x) * r / d, z = q.z + (o.z - q.z) * r / d }; if free(c.x, c.z) then list[i] = c end end
            end
          end
          if list[i] ~= q then break end
        end
      end
    end
    points = list
    for _, q in ipairs(points) do
      local w = around(x, z, q.x, q.z)
      -- still no way there: left out; if it is the only one: as close as possible
      if not w.short or #points == 1 then
        for _, v in ipairs(w) do t[#t + 1] = v end
        if not w.short then t[#t + 1] = q; x, z = q.x, q.z elseif #w > 0 then x, z = w[#w].x, w[#w].z; w[#w].via = nil end
      end
    end
    if loop and #points > 1 then for _, v in ipairs(around(x, z, points[1].x, points[1].z)) do t[#t + 1] = v end end
    if #t == 0 then t[1] = { x = p.x, z = p.z } end
    return t
  end
  -- is it in, or right above, its silo?
  local function silo(p)
    local s = conf.silo
    return s and p.y < s.top + 30 and (p.x - s.x) ^ 2 + (p.z - s.z) ^ 2 < 144 and s or nil
  end
  local function goHome()
    local p = pose(); local w = around(p.x, p.z, st.home.x, st.home.z)
    st.auto = ground ~= nil; st.fresh = true
    st.drop, st.dropping, st.closing = nil, nil, nil
    if silo(p) and p.y < conf.silo.top + 5 then st.task, st.shaft = "land", "down"; return end
    st.shaft = nil
    if #w > 0 then st.route, st.leg, st.loop, st.back, st.task, st.laps = w, 1, false, true, "route", 0 else st.task = "home" end
  end
  -- A silo: conf.silo = { x, z, top }, top = height of its door. The drone leaves and comes home through it. "up": wait below the
  -- door until it is open, then through it; "down": wait above it, in the middle, then through it. The door swings or slides
  -- above the hole, so the places to wait are well away from it. REACH: how far the drone reaches up and down from its middle; a lid of 16 blocks needs 17 above or below the hole.
  local REACH = 10
  local door = { asked = -99, heard = -99, left = 0, stay = 0 }
  local settled, bumps, notBefore = 0, 0, 0
  local heading, turned = nil, 0                                       -- while it creeps to the middle
  -- the height to go to, and whether it is on its way through the door
  local function shaft(s, p, v, dist)
    local below, above = s.top - REACH - 18, s.top + REACH + 18
    local calm = dist < 0.4 and math.sqrt(v.x * v.x + v.z * v.z) < 0.2
    settled = calm and settled + 1 or 0
    -- It pushes against something: the door is not open after all. Back, and try again a little later.
    if st.through and math.abs(v.y) < 0.3 and (st.shaft == "up" and p.y > below + 3 and p.y < s.top - 2 or st.shaft == "down" and p.y < above - 3 and p.y > s.top + 2) then bumps = bumps + 1 else bumps = 0 end
    if bumps > 60 then bumps, st.through, notBefore = 0, nil, os.clock() + 15; note = "the silo door is shut" end
    local function ask(want)
      if os.clock() > door.asked + 1 then door.asked = os.clock(); door.want = want; send({ kind = "door", want = want }) end
      note = os.clock() > door.heard + 8 and "no answer from the silo door" or door.stay > 0 and door.stay < 22 and "the silo door closes too soon, 25 s needed" or "waiting for the silo door"
    end
    -- it takes about 20 seconds: only go when the door stays open for that long
    if os.clock() < notBefore then return st.shaft == "up" and below or above end
    local open = os.clock() < door.heard + 3 and door.open and door.left >= 22
    if st.shaft == "up" then
      -- first to the middle, a little above the ground
      if not st.centred and p.y < st.home.y + 14 and st.home.y + 14 < below then
        if settled > 20 then st.centred = true end
        return st.home.y + 9
      end
      -- Out. It stays above the silo until the door is shut: its beacon keeps the door running, and nobody finds it open.
      if p.y > above - 1 or st.closing then
        if not st.closing or st.closing > os.clock() then st.closing, door.shut = os.clock(), nil end
        if not door.shut and os.clock() < st.closing + (door.heard > st.closing and 60 or 8) then ask("shut"); note = "waiting until the silo door is shut"; return above end
        st.shaft, st.through, st.closing = nil, nil, nil; st.fresh = true; note = "ready"; return above
      end
      if p.y > s.top - 3 then st.through = true end                       -- already in the door: only up
      if not st.through and math.abs(p.y - below) < 5 and settled > 15 then ask("open"); if open then st.through = true; note = "ready" end end
      return st.through and above + 12 or below
    end
    if not silo(p) then return above end
    if p.y < below then
      if st.through then st.through = nil; send({ kind = "door", want = "close" }); note = "ready" end
      return st.home.y
    end
    if st.through and p.y > s.top + REACH + 1 and dist > 1.6 then st.through = nil end      -- not over the middle any more: up again
    if not st.through and p.y < s.top + REACH - 1 then st.through = true end                 -- in the middle of it: only down
    if not st.through and p.y < above + 4 and settled > 15 then ask("open"); if open then st.through = true; note = "ready" end end
    return st.through and st.home.y or above
  end
  -- To the middle, slowly, nose or tail first: whichever is nearer.
  local function creep(dx, dz, dist, yaw, v)
    if dist > 2.5 then
      heading = nil
      local want = math.min(0.4 * dist, 1)
      local ax, az = dx / dist * want - 1.2 * v.x, dz / dist * want - 1.2 * v.z
      local err, back = wrap(math.atan2(ax, -az) - yaw), 1
      if math.abs(err) > math.pi / 2 then err, back = wrap(err + math.pi), -1 end
      return back * want * math.max(0, math.cos(err)) ^ 4, limit(err * 1.4, math.min(0.7, math.sqrt(math.abs(err) * 200 * motors.left.arm * motors.left.props * air / turning)))
    end
    -- Close by: it can only push along its nose. So it keeps one heading until all is well in that direction, and then turns to
    -- what is left. (Turning all the time makes it circle around the middle for ever.)
    local fx, fz = forward(yaw)
    local qx, qz = dx - 3 * v.x, dz - 3 * v.z
    local ax, az = forward(heading or yaw)
    local along, across, now = math.abs(qx * ax + qz * az), math.abs(qx * az - qz * ax), os.clock()
    if not heading or now < turned or across > 0.2 and across > along and now > turned + 3 then
      heading, turned = math.atan2(qx, -qz), now
      if math.abs(wrap(heading - yaw)) > math.pi / 2 then heading = wrap(heading + math.pi) end
    end
    local err = wrap(heading - yaw)
    if math.abs(err) > 0.3 then turned = now end                                          -- counts from when it points there
    return math.abs(err) > 0.4 and v.x * fx + v.z * fz or limit(0.3 * (dx * fx + dz * fz), 0.6), limit(err * 0.9, 0.6)
  end
  -- Bombs: a dispenser under the redstone relay. One every half second, while it stays above the target.
  local dropAt, dropOn = 0, false
  local function drop()
    if not relay then st.drop = nil return end
    if st.allSides then st.drop, st.dropping = nil, nil; note = "bombs: the burner has to be behind the relay"; return end
    local now = os.clock()
    if dropOn then
      if now >= dropAt + 0.25 then relay.setOutput("bottom", false); dropOn, dropAt = false, now end
    elseif now >= dropAt + 0.25 then
      if st.drop <= 0 then st.drop, st.dropping, dropAt = nil, nil, 0; return end
      dropAt = now; st.drop = st.drop - 1; relay.setOutput("bottom", true); dropOn = true; note = "bombs left: " .. st.drop
      if st.drop == 0 then note = "ready" end
    end
  end

  local back = false
  local function goal()
    if st.task == "route" and st.drop and st.leg == #st.route then return st.route[st.leg], 5 end
    if st.task == "route" then return st.route[st.leg], (st.leg < #st.route or st.loop) and 18 or 6
    elseif st.task == "home" or st.task == "land" then return st.home, 4
    elseif st.task == "hover" then
      -- Stay at this place: go back when the drone has drifted away.
      local p = pose()
      if not st.at then st.at = { x = p.x, z = p.z }; back = false; save("recon.state", st) end
      local d = math.sqrt((st.at.x - p.x) ^ 2 + (st.at.z - p.z) ^ 2)
      if d > 5 then back = true elseif d < 1.5 then back = false end
      if back then return st.at, 1.5 end
    end
  end
  -- Where it is going next, for the yellow line on the map and for looking ahead.
  local function plan()
    local t = {}
    if st.task == "route" then
      for i = st.leg, #st.route do t[#t + 1] = st.route[i] end
      if st.loop then for i = 1, st.leg do t[#t + 1] = st.route[i] end elseif st.back then t[#t + 1] = st.home end
    elseif st.task == "home" then t[1] = st.home end
    return t
  end
  -- Looks along the way on the map of the ground. Gives the highest ground around here (up to 160 blocks ahead), and how fast
  -- the drone may fly so that it is high enough in time everywhere.
  local function survey(p, v, to)
    local near, fast, front = nil, 99, nil                    -- front: only what is still ahead
    if not ground then return near, fast end
    local function at(x, z, s)
      local h = ground.near(x, z)
      if not h then return end
      if s <= 160 and (not near or h > near) then near = h end
      if s > 0 and s <= 160 and (not front or h > front) then front = h end
      local up = math.min(h + CLEAR, ceiling()) - p.y
      if s > 0 and up > 0 then fast = math.min(fast, math.max(0, s - 28) * RISE / up) end
    end
    at(p.x, p.z, 0); at(p.x - v.x * 2, p.z - v.z * 2, 0)
    if not to then return near, fast, front end
    local x, z, s, points = p.x, p.z, 0, st.task == "land" and { to } or plan()
    for _, q in ipairs(points) do
      local dx, dz = q.x - x, q.z - z
      local len = math.sqrt(dx * dx + dz * dz)
      for d = 16, len, 16 do if s + d > 320 then return near, fast, front end at(x + dx / len * d, z + dz / len * d, s + d) end
      x, z, s = q.x, q.z, s + len; at(x, z, math.max(1, s))
    end
    return near, fast, front
  end
  -- Optical sensors, both optional: one looks ahead (hills), one looks down (height above the ground). Which is which is
  -- seen at the first climb: the one that looks down gets further from the ground.
  local eyes, reach, first = {}, 0, nil
  peripheral.find("optical_sensor", function(n, s)
    for _, range in ipairs { 64, 48, 32, 24, 15 } do if pcall(s.setRange, range) and s.getRange() == range then break end end
    eyes[#eyes + 1] = { name = n, s = s }; reach = math.max(reach, s.getRange())
  end)
  local function look(name)
    for _, e in ipairs(eyes) do if e.name == name then return e.d end end
  end
  -- They are read beside the flying, because the answer takes a few ticks.
  local function gaze()
    if #eyes == 0 then while true do sleep(60) end end
    while true do
      local t = {}
      for i, e in ipairs(eyes) do t[i] = function() e.d = e.s.hasHit() and e.s.getDistance() or nil; e.ready = true end end
      parallel.waitForAll(table.unpack(t)); sleep(st.idle and 1 or 0.1)
    end
  end
  local function whichEye(p)
    if conf.below or #eyes == 0 then return end
    for _, e in ipairs(eyes) do if not e.ready then return end end
    if not first or p.y < first.y then first = { y = p.y }; for _, e in ipairs(eyes) do first[e.name] = e.d end end
    if p.y - first.y < 4 then return end
    for _, e in ipairs(eyes) do
      local d = e.d
      if d and first[e.name] and math.abs(d - first[e.name] - (p.y - first.y)) < 1.5 then conf.below = e.name end
    end
    for _, e in ipairs(eyes) do if e.name ~= conf.below then conf.ahead = e.name end end
    if conf.below or p.y - first.y > 12 then conf.below = conf.below or "none"; save(CONF, conf) end
  end

  local hillUntil, under, high, stuck, blocked = 0, nil, nil, 0, nil
  local against, lastA, lastC, offside, airY = 0, nil, nil, 0, nil
  local function fly()
    if st.idle then
      burner(0); allStop(); note = "on the ground, waiting for an order"; print(note)
      while st.idle do sleep(0.3) end
      note = "testing motors"; if ok then note = "ready" end
    end
    while not ok do
      whichEye((pose()))
      ok = learn()
      note = ok and "ready" or motors.lift and "engines not running: put fuel in all three" or "can't lift off yet: burner on? fuel in all three engines?"
      print(note)
      if not ok then sleep(6) end
    end
    local top = conf.speed or 20
    -- It has to be able to stop within what the sensor sees.
    if conf.ahead or #eyes > 0 then top = math.min(top, math.sqrt(6 * math.max(1, reach - 5))) end
    while true do
      if st.idle then return end
      local p, yaw, v, w, up = pose()
      local to, reached = goal()
      local tube = silo(p)
      if st.shaft and not conf.silo then st.shaft = nil end
      if st.shaft then to = conf.silo elseif tube and st.task == "hover" and not st.parked and p.y < tube.top + REACH then to = tube else tube = nil end
      if math.abs(p.y - (airY or -999)) > 2 then air, airY = airAt(p), p.y end
      local fx, fz = forward(yaw)
      local ahead = v.x * fx + v.z * fz
      local wantY, vf, turn = st.y, 0, 0
      local near, safe, front = survey(p, v, to)
      high = near
      -- Landed: stay on the ground (a bit of weight on it) until the next order.
      local parked = st.task == "hover" and st.parked
      if st.task ~= "hover" then st.parked = nil end
      if parked then wantY = st.home.y - 0.4 end
      if near and st.task ~= "land" and not parked and not tube then
        if st.auto and st.task ~= "hover" then wantY = near + (conf.above or 60) end
        wantY = math.max(wantY, near + CLEAR)
      end
      -- near its silo: above the open door, which stands up beside the hole
      if conf.silo and not st.shaft and not tube and not parked and p.y > conf.silo.top and (p.x - conf.silo.x) ^ 2 + (p.z - conf.silo.z) ^ 2 < 1600 then
        wantY = math.max(wantY, conf.silo.top + REACH + 18)
      end
      if st.drop and st.task == "route" and st.leg == #st.route and ground then
        -- low enough that TNT (4 seconds) gets down in time
        local d = (to.x - p.x) ^ 2 + (to.z - p.z) ^ 2
        local low = (ground.near(to.x, to.z, 30) or near or p.y) + 28
        if d < 1600 then wantY = math.max(low, (ground.near(p.x, p.z, 30) or 0) + 22)
        elseif d < (3 * (p.y - low)) ^ 2 then wantY = math.max(low, (near or low) + CLEAR + 5) end                  -- goes down on the way there
      end
      if st.shaft or tube then                                   -- nothing of this in the silo
      elseif wantY > ceiling() and st.task ~= "land" then
        wantY = ceiling()
        if front and front + 11 > ceiling() then safe = 0; note = "the mountain ahead is too high (" .. front .. ")"
          -- happens when it turned out to fly less high than thought: plan again
          blocked = (blocked or 0) + 1
          if blocked % 250 == 75 then os.queueEvent("recon_plan", st.task == "home" and "home" or "rest") end
        else blocked = nil end
      elseif note:find("too high") then note = "ready" end
      whichEye(p)
      under = look(conf.below)
      if st.shaft or tube then
        local dx, dz = to.x - p.x, to.z - p.z
        local dist = math.sqrt(dx * dx + dz * dz); st.togo, offside = round(dist), dist
        if st.shaft then wantY = shaft(to, p, v, dist)
        else local low, top = tube.top - REACH - 18, tube.top + REACH; wantY = (st.y > low and st.y < top) and low or st.y end
        vf, turn = creep(dx, dz, dist, yaw, v)
      elseif st.dropping then
        local dx, dz = to.x - p.x, to.z - p.z
        local dist = math.max(0.01, math.sqrt(dx * dx + dz * dz)); st.togo = round(dist)
        if dist > 12 then st.dropping = nil end
        -- the first one when it hangs still above the target, then all of them
        if dropAt > 0 or dist < 1 and math.sqrt(v.x * v.x + v.z * v.z) < 0.5 and math.abs(p.y - wantY) < 5 then drop() end
        vf, turn = creep(dx, dz, dist, yaw, v)
      elseif to then
        local dx, dz = to.x - p.x, to.z - p.z
        local dist = math.sqrt(dx * dx + dz * dz)
        st.togo = round(dist)
        if st.task ~= "hover" then st.at = nil end
        if conf.silo and st.task == "home" and p.y < conf.silo.top + REACH + 12 then reached = -1 end
        if dist < reached and st.task == "route" and st.drop and st.leg == #st.route then
          st.dropping = true; dropAt = 0
        elseif dist < reached then
          if st.task == "route" then
            st.leg = st.leg + 1
            if st.leg > #st.route then
              st.leg = 1; st.laps = (st.laps or 0) + 1
              if not st.loop or st.want and st.laps >= st.want then st.task = "hover"; st.y = math.max(p.y, wantY); if st.back then os.queueEvent("recon_plan", "home") end end
            end
            st.fresh = true; save("recon.state", st)
          elseif st.task == "home" then st.task = "land"; st.shaft = conf.silo and "down" or nil; st.fresh = true; save("recon.state", st) end
        end
        local fast = math.min(top, safe, st.task == "route" and reached == 18 and 6 + dist * 0.2 or math.min(dist * 0.3, math.sqrt(4 * air * dist)))
        local climbing = st.takeoff and p.y < math.min(wantY - 1, ground and st.takeoff or wantY - 8)
        if not climbing then st.takeoff = nil end
        if climbing or (st.task == "land" and dist < 2) then fast = 0 end
        -- home in a silo: high enough for its open door first
        if conf.silo and st.task == "home" and dist < math.max(150, 3 * (conf.silo.top + REACH + 18 - p.y)) then
          wantY = math.max(wantY, conf.silo.top + REACH + 18)
          if p.y < wantY - 6 then fast = math.min(fast, math.max(0, dist - 40) * 0.2) end
        end
        if st.task == "land" then wantY = dist < 5 and st.home.y or math.max(p.y, st.home.y) end
        -- Aim where the push has to go: towards the target, and against any sideways drift.
        local ux, uz = dx / math.max(dist, 0.1), dz / math.max(dist, 0.1)
        local ax, az = ux * fast + 0.8 * (ux * fast - v.x), uz * fast + 0.8 * (uz * fast - v.z)
        if not st.takeoff and dist > 12 and conf.ahead then
          local d = look(conf.ahead)
          if d and d < 8 + ahead * 3.2 then hillUntil = os.clock() + 1.5; fast = math.min(fast, math.max(0, (d - 6) * 0.35)) end
          if os.clock() < hillUntil then wantY = math.max(wantY, p.y + 14); fast = math.min(fast, 5) end
          if under and under < 10 then wantY = math.max(wantY, p.y + 11 - under) end
        end
        if fast > 0.5 then
          local err = wrap(math.atan2(ax, -az) - yaw)
          vf = fast * math.max(0, math.cos(err)) ^ 2
          turn = limit(err * 1.6, math.min(0.9, math.sqrt(math.abs(err) * 100 * motors.left.arm * motors.left.props * air / turning)))
        end
      end
      -- Turning right is a negative turn around the up axis.
      local arm, props = (motors.left.arm + motors.right.arm) / 2, math.min(motors.left.props, motors.right.props)
      local side = limit(turning * 1.2 * (turn + w.y) / (2 * arm), 110 * props * air)
      -- What holds the drone back is measured, like in climb.
      local now = os.clock()
      if lastA and now > lastC then
        local did = pushes(motors.left, lastA.ahead) + pushes(motors.right, lastA.ahead)
        against = limit(against + (mass * ((v.x - lastA.x) * fx + (v.z - lastA.z) * fz) / (now - lastC) - did - against) * 0.08, 2 * props * 250 * air)
      end
      lastA, lastC = { x = v.x, z = v.z, ahead = ahead }, now
      local most = 2 * props * (250 - 10 * math.min(20, math.abs(ahead))) * air
      if (vf - ahead) * ahead < 0 then most = most * 0.5 end                              -- brakes gently, or it tips over
      -- (also when it creeps to the middle: a drone that hangs a little tilted is pushed along by its lift propeller)
      local closeBy = st.shaft or tube or st.dropping
      local thrust = limit((closeBy and 1.2 or 0.57) * mass * (vf - ahead) - ((vf > 1 or closeBy) and against or 0), most)
      local ey = wantY - p.y
      local vy = math.abs(ey) < 0.5 and 0 or limit(ey * ((st.shaft or tube) and 0.11 or 0.25), 5)       -- a balloon stops slowly
      if st.shaft then vy = vy * limit(1.6 - offside, 0.35, 1) end           -- off the middle: slower, falling pushes it sideways
      if up.y < 0.6 then thrust = 0 end
      jobs = {}
      climb(vy, v, p); push(motors.left, thrust / 2 + side, ahead); push(motors.right, thrust / 2 - side, ahead)
      local todo = jobs; jobs = nil
      if #todo > 0 then parallel.waitForAll(table.unpack(todo)) end
      -- As high as it can go? Remember that, so it doesn't try again and again.
      if vy > 1.5 and v.y < 0.2 and note == "ready" and not st.shaft and p.y > st.home.y + 40 then stuck = stuck + 1 else stuck = 0 end
      if stuck > 600 then conf.ceiling = math.floor(p.y) - 1; save(CONF, conf); stuck = 0 end
      st.tilt = up.y
      if st.task == "land" and wantY == st.home.y and math.abs(ey) < 1.2 and math.abs(v.y) < 0.5 then st.task = "hover"; st.y = st.home.y; st.shaft, st.through = nil, nil; st.parked, st.idle = true, conf.levitite == 0; save("recon.state", st); note = "home" end
      if os.clock() > (st.saved or 0) + 30 or (st.saved or 0) > os.clock() then st.saved = os.clock(); save("recon.state", st) end
      sleep(0.05)
    end
  end

  local function watch()
    while true do
      if radar then
        for _, t in ipairs(radar.getTracks()) do
          if tostring(t.entityType):find("player") and not t.friendly then
            local s = { kind = "seen", id = t.id, x = round(t.position.x), y = round(t.position.y), z = round(t.position.z), time = os.epoch("utc") }
            local last = seen[t.id]
            if not last or s.time - last.time > 3000 then seen[t.id] = s; send(s) end
          end
        end
      end
      sleep(0.5)
    end
  end

  local function report()
    local n = 0
    while true do
      local p, yaw, v = pose()
      if ok and dead() then note = "NO POWER, engines out of fuel" elseif note:find("NO POWER") then note = "ready" end
      send({ kind = "status", x = round(p.x), y = round(p.y), z = round(p.z), yaw = round(yaw * 100) / 100, speed = round(math.sqrt(v.x * v.x + v.z * v.z) * 10) / 10,
        up = round(v.y * 10) / 10, task = st.idle and "on the pad" or st.shaft and "silo " .. st.shaft or st.task, leg = st.leg, legs = st.route and #st.route, togo = st.togo, tilt = st.tilt and round(st.tilt * 100), note = note, radar = radar ~= nil,
        under = under and round(under), high = high, burner = level, push = motors.lift and motors.lift.rpm, props = motors.left and motors.left.props, arm = motors.left and motors.left.arm and round(motors.left.arm), hill = os.clock() < hillUntil or nil, ground = ground and ground.id or "none", ceiling = ceiling(),
        homeX = round(st.home.x), homeZ = round(st.home.z) })
      if st.fresh or n % 10 == 0 then
        st.fresh = nil
        local t = {}
        for _, q in ipairs(plan()) do t[#t + 1] = round(q.x); t[#t + 1] = round(q.z) end
        send({ kind = "plan", points = t })
      end
      n = n + 1; sleep(1)
    end
  end

  -- Planning takes a moment, so it is done beside the steering.
  local function planner()
    while true do
      local _, what = os.pullEvent("recon_plan")
      if what == "home" then goHome()
      elseif st.task == "route" and ground then
        local rest = {}; for i = st.leg, #st.route do if not st.route[i].via then rest[#rest + 1] = st.route[i] end end
        if #rest > 0 then local r = detour(rest); st.route, st.leg, st.loop, st.fresh = r, 1, false, true end
      end
      save("recon.state", st)
    end
  end

  local function listen()
    while true do
      local _, _, _, _, m = os.pullEvent("modem_message")
      if type(m) == "table" and m.recon and m.pass == conf.pass and m.kind == "door-is" then
        door.heard, door.open, door.left, door.stay, door.shut = os.clock(), m.open, m.left or 0, m.stay or 0, m.shut
      elseif type(m) == "table" and m.recon and m.pass == conf.pass and m.order and (not m.to or m.to == conf.name) then
        local p = pose()
        if m.order == "ground" then
          local f = fs.open("map.heights", "wb"); if f then pcall(f.write, m.data); pcall(f.close); ground = loadGround() end
        else
          note = ok and "ready" or note; st.at = nil; st.fresh = true
          local moving = m.order == "route" and m.route and #m.route > 0
          if moving then st.idle, st.centred = nil, nil; if st.shaft == "down" then st.through = nil end
            st.shaft = silo(p) and p.y < conf.silo.top + REACH + 17 and "up" or nil; st.drop, st.dropping = m.drop, nil end
          if math.abs(p.x - st.home.x) + math.abs(p.z - st.home.z) < 12 and math.abs(p.y - st.home.y) < 8 then st.takeoff = st.home.y + 16 end
          if moving then
            local r = detour(m.route, m.loop); st.route, st.leg, st.laps, st.want, st.loop, st.back, st.task = r, 1, 0, m.laps, m.loop, m.back, "route"
            st.auto = m.y == nil and ground ~= nil; st.y = m.y or ground and p.y or 140
          elseif m.order == "home" then if not st.idle then goHome() end
          elseif m.order == "hover" then if not st.idle then st.y = p.y; st.task = "hover"; st.shaft, st.through, st.drop, st.dropping = nil, nil, nil, nil end
          elseif m.order == "sethome" then st.home = { x = p.x, y = p.y, z = p.z }
          elseif m.order == "silo" then
            conf.silo = m.top and { x = m.x or st.home.x, z = m.z or st.home.z, top = m.top } or nil; save(CONF, conf)
            if not conf.silo then st.shaft = nil end
          elseif m.order == "set" then conf[m.key] = m.value; save(CONF, conf); if m.key == "speed" then conf.speed = m.value end end
          save("recon.state", st)
        end
      end
    end
  end
  parallel.waitForAny(function() while true do fly() end end, gaze, watch, report, listen, planner)
end

local sweep, mapStation
------------------------------------------------------------------------------------------- the map (Tom's Peripherals: a GPU and monitors)
-- Back and forth over an area. Lines 240 blocks apart: the radar sees about 170 to each side.
function sweep(x1, z1, x2, z2, way, gap)
  gap = gap or 240
  local t, flip = {}, false
  local ax, bx, az, bz = math.min(x1, x2), math.max(x1, x2), math.min(z1, z2), math.max(z1, z2)
  local function add(px, pz, qx, qz)
    if flip then px, pz, qx, qz = qx, qz, px, pz end
    t[#t + 1] = { x = round(px), z = round(pz) }; if px ~= qx or pz ~= qz then t[#t + 1] = { x = round(qx), z = round(qz) } end
    flip = not flip
  end
  -- even spacing, half a step away from the edges
  local function lines(from, to, f) local n = math.max(1, math.ceil((to - from) / gap)); for i = 1, n do f(from + (to - from) * (i - 0.5) / n) end end
  if way == "ns" then lines(ax, bx, function(x) add(x, bz, x, az) end)
  elseif way == "diag" then
    gap = gap * 1.414
    lines(ax - bz, bx - az, function(c) -- the line x - z = c inside the area
      local lo, hi = math.max(ax, az + c), math.min(bx, bz + c)
      if hi >= lo then add(lo, lo - c, hi, hi - c) end
    end)
  else lines(az, bz, function(z) add(ax, z, bx, z) end) end
  return t
end

function mapStation(o)
  local gpu = peripheral.find("tm_gpu")
  if not gpu then return end
  local info = load("map.info", { x = 0, z = 0 })
  local s = { name = peripheral.getName(gpu) }
  gpu.refreshSize(); sleep(0.2); gpu.setSize(64)
  local W, H = gpu.getSize()
  if W < 192 or H < 192 then o.say("The map wall is too small: 4 x 3 monitors or more"); return end
  local PW = W >= 576 and 160 or W >= 448 and 128 or 104
  local MW = W - PW                                            -- the map is on the left, the buttons are on the right
  local views = {}
  for _, k in ipairs { "all", "wide", "far", "near" } do     -- from the whole map to close by
    if info[k] and fs.exists("map." .. k) then
      local f = fs.open("map." .. k, "rb"); local raw = f.readAll(); f.close()
      local buf = gpu.newBuffer(#raw)
      for i = 1, #raw, 4000 do buf.write(raw:byte(i, math.min(#raw, i + 3999))) end
      local good, img = pcall(gpu.decodeImage, buf.ref()); buf.free()
      if good then views[#views + 1] = { img = img, ref = img.ref(), scale = info[k] } else o.say("Map picture: " .. tostring(img)) end
    end
  end
  if #views == 0 then views[1] = { scale = 16 }; views[2] = { scale = 8 }; o.say("No map picture on this computer (map.far, map.near)") end
  local zoom, vx, vz = 1, 0, 0
  local function scale() return views[zoom].scale end
  local function center(x, z)
    -- not past the edge of the map
    local hw, hh = MW / 2 * scale(), H / 2 * scale()
    if info.w and info.w > 2 * hw then x = math.max(info.x + hw, math.min(info.x + info.w - hw, x)) elseif info.w then x = info.x + info.w / 2 end
    if info.h and info.h > 2 * hh then z = math.max(info.z + hh, math.min(info.z + info.h - hh, z)) elseif info.h then z = info.z + info.h / 2 end
    vx = math.floor((x - MW / 2 * scale()) / scale()) * scale(); vz = math.floor((z - H / 2 * scale()) / scale()) * scale() end
  center(info.x + 256 * 17, info.z + 304 * 16)
  local function screen(x, z) return (x - vx) / scale() + 1, (z - vz) / scale() + 1 end

  -- where the drones have been
  local trails = {}
  local function trail(name) if not trails[name] then trails[name] = {} end return trails[name] end
  if fs.exists("recon.trail") then
    for l in io.lines("recon.trail") do
      local x, z, name = l:match("^(%S+) (%S+) (.+)$")
      if name then local t = trail(name); t[#t + 1] = x == "-" and false or { tonumber(x), tonumber(z) } end
    end
  end
  for _, t in pairs(trails) do while #t > 3000 do table.remove(t, 1) end end
  local function note(name, p)
    local t = trail(name); t[#t + 1] = p
    if #t > 3500 then local n = {}; for i = #t - 2999, #t do n[#n + 1] = t[i] end; trails[name] = n end
    if fs.exists("recon.trail") and fs.getSize("recon.trail") > 90000 then
      local f = fs.open("recon.trail", "w"); if not f then return end
      for k, all in pairs(trails) do for i = math.max(1, #all - 1999), #all do local q = all[i]; f.write(q and (q[1] .. " " .. q[2] .. " " .. k .. "\n") or ("- - " .. k .. "\n")) end end
      f.close()
    else local f = fs.open("recon.trail", "a"); if f then pcall(f.write, p and (p[1] .. " " .. p[2] .. " " .. name .. "\n") or ("- - " .. name .. "\n")); pcall(f.close) end end
  end
  local seenAt = {}
  function s.moved(d)
    local t = trail(d.from); local l = t[#t]
    local gone = l and math.max(math.abs(l[1] - d.x), math.abs(l[2] - d.z))
    if not l or gone > 24 then
      if l and (gone > 400 or os.clock() - (seenAt[d.from] or -99) > 60 and gone > 100) then note(d.from, false) end
      note(d.from, { d.x, d.z })
    end
    seenAt[d.from] = os.clock()
  end
  function s.forget() trails = {}; fs.delete("recon.trail") end

  local mode, corner, draft, way, step, follow, picked = "fly", nil, {}, "ew", 250, true, nil
  local WAYS = { ew = "ROWS", ns = "COLUMNS", diag = "DIAGONAL" }
  local function drone()
    if picked and o.drones[picked] then return o.drones[picked] end
    picked = next(o.drones); return picked and o.drones[picked]
  end
  local function send(points, back, bombs)
    local d = drone()
    if not d or #points == 0 then o.say(d and "Nothing planned yet" or "No drone heard yet"); return end
    o.order({ order = "route", to = picked, route = points, back = back, drop = bombs or nil })
    d.plan = {}; for _, q in ipairs(points) do d.plan[#d.plan + 1] = q.x; d.plan[#d.plan + 1] = q.z end
    draft, corner = {}, nil; o.say("Sent: " .. #points .. (#points == 1 and " point" or " points"))
  end
  -- one step further from where the plan ends
  local function go(dx, dz)
    local d = drone(); if not d then o.say("No drone heard yet"); return end
    local t, x, z = {}, d.x, d.z
    if d.task == "route" and d.plan then for i = 1, #d.plan, 2 do x, z = d.plan[i], d.plan[i + 1]; t[#t + 1] = { x = x, z = z } end end
    local k = dx ~= 0 and dz ~= 0 and 0.7071 or 1
    t[#t + 1] = { x = round(x + dx * step * k), z = round(z + dz * step * k) }; send(t)
  end

  local buttons = {}
  local function layout()
    local x, w, rows, top = MW + 5, PW - 8, 9, 92
    local bh = math.min(30, math.floor((H - top) / rows) - 3)
    local y, B = top, buttons
    local function row(list)
      local bw = math.floor((w - 3 * (#list - 1)) / #list)
      for i, b in ipairs(list) do b.row = list; b.x, b.y, b.w, b.h = x + (i - 1) * (bw + 3), y, bw, bh; B[#B + 1] = b end
      y = y + bh + 3
    end
    local function fly(l, dx, dz) return { l, function() go(dx, dz) end } end
    row { fly("NW", -1, -1), fly("N", 0, -1), fly("NE", 1, -1) }
    row { fly("W", -1, 0), { "STOP", function() o.order({ order = "hover", to = picked }); draft = {} end, colour = 0x8A2F2F }, fly("E", 1, 0) }
    row { fly("SW", -1, 1), fly("S", 0, 1), fly("SE", 1, 1) }
    row { { function() return "STEP " .. step end, function() step = step == 100 and 250 or step == 250 and 500 or step == 500 and 1000 or 100 end } }
    local function pick(l, m) return { l, function() mode = m; corner = nil; if m ~= "route" then draft = {} end end, on = function() return mode == m end } end
    row { pick("FLY", "fly"), pick("ROUTE", "route"), pick("AREA", "area"), pick("BOMB", "bomb") }
    row { { function() return WAYS[way] end, function() way = way == "ew" and "ns" or way == "ns" and "diag" or "ew"; if s.area then local a = s.area; draft = sweep(a[1], a[2], a[3], a[4], way) end end } }
    row { { "START", function() send(draft, mode ~= "route", mode == "bomb" and 4) end, colour = 0x2F7A3A }, { "CLEAR", function() draft, corner, s.area = {}, nil, nil end } }
    row { { "HOME", function() o.order({ order = "home", to = picked }); draft = {} end }, { "FOLLOW", function() follow = not follow end, on = function() return follow end } }
    row { { "-", function() local x, z = vx + MW / 2 * scale(), vz + H / 2 * scale(); zoom = math.max(1, zoom - 1); center(x, z) end },
      { "+", function() local x, z = vx + MW / 2 * scale(), vz + H / 2 * scale(); local d = drone(); if d and follow then x, z = d.x, d.z end; zoom = math.min(#views, zoom + 1); center(x, z) end } }
  end
  layout()

  -- A line on the map, cut off at the edge of the map.
  local function line(x1, y1, x2, y2, c, thick)
    local lx, ly, hx, hy = 3, 3, MW - 3, H - 3
    local t0, t1, dx, dy = 0, 1, x2 - x1, y2 - y1
    for _, e in ipairs { { -dx, x1 - lx }, { dx, hx - x1 }, { -dy, y1 - ly }, { dy, hy - y1 } } do
      if e[1] == 0 then if e[2] < 0 then return end
      else local r = e[2] / e[1]; if e[1] < 0 then if r > t1 then return elseif r > t0 then t0 = r end elseif r < t0 then return elseif r < t1 then t1 = r end end
    end
    x1, y1, x2, y2 = round(x1 + t0 * dx), round(y1 + t0 * dy), round(x1 + t1 * dx), round(y1 + t1 * dy)
    local steep = math.abs(dx) <= math.abs(dy)
    for _, k in ipairs(thick and { -1, 2 } or { -1, 1 }) do if steep then gpu.line(x1 + k, y1, x2 + k, y2, 0x14181E) else gpu.line(x1, y1 + k, x2, y2 + k, 0x14181E) end end
    gpu.line(x1, y1, x2, y2, c)
    if thick then if math.abs(dx) > math.abs(dy) then gpu.line(x1, y1 + 1, x2, y2 + 1, c) else gpu.line(x1 + 1, y1, x2 + 1, y2, c) end end
  end
  local function box(x, y, r, c) x, y = round(x), round(y); if x - r >= 1 and y - r >= 1 and x + r <= MW and y + r <= H then gpu.filledRectangle(x - r, y - r, 2 * r + 1, 2 * r + 1, c); return true end end
  local function text(x, y, t, c, most)
    t = tostring(t); most = most or PW - 8
    while #t > 1 and gpu.getTextLength(t, 1, 1) > most do t = t:sub(1, -2) end
    gpu.drawText(round(x), round(y), t, c, -1, 1, 1)
  end
  local function label(x, y, t, c) x, y = round(x), round(y); local l = gpu.getTextLength(t, 1, 1); if x > 1 and y > 1 and x + l < MW - 2 and y + 18 < H then gpu.filledRectangle(x - 1, y, l + 2, 17, 0x101418); gpu.drawText(x, y, t, c, -1, 1, 1) end end

  function s.draw()
    local d = drone()
    if follow and d then
      local x, y = screen(d.x, d.z)
      if x < MW * 0.2 or x > MW * 0.8 or y < H * 0.2 or y > H * 0.8 then center(d.x, d.z) end
    end
    gpu.filledRectangle(1, 1, W, H, 0x0E1116)
    local v = views[zoom]
    if v.ref then gpu.drawImage(round((info.x - vx) / v.scale) + 1, round((info.z - vz) / v.scale) + 1, v.ref) end
    -- names of players first, so that they don't hide the lines
    for id, c in pairs(o.contacts) do local x, y = screen(c.x, c.z); if x > 0 and x < MW then label(x + 7, y - 20, o.conf.names[id] or "player", 0xFF9DEE) end end
    -- red: where it has been
    for _, t in pairs(trails) do
      local lx, ly
      for i = 1, #t do
        if t[i] then local x, y = screen(t[i][1], t[i][2]); if lx then line(lx, ly, x, y, 0xFF2A2A, true) end; lx, ly = x, y else lx = nil end
      end
      if d and t == trails[d.from] and lx then local x, y = screen(d.x, d.z); line(lx, ly, x, y, 0xFF2A2A, true) end
    end
    -- yellow: where it is going to be
    for _, q in pairs(o.drones) do
      if q.plan and #q.plan > 0 then
        local lx, ly = screen(q.x, q.z)
        for i = 1, #q.plan, 2 do local x, y = screen(q.plan[i], q.plan[i + 1]); line(lx, ly, x, y, 0xFFE11A, true); lx, ly = x, y; box(x, y, 1, 0xFFFFFF) end
      end
    end
    -- white: planned here, not sent yet
    local lx, ly; if d then lx, ly = screen(d.x, d.z) end
    for _, q in ipairs(draft) do local x, y = screen(q.x, q.z); if lx then line(lx, ly, x, y, 0xFFFFFF) end; box(x, y, 2, 0xFFE11A); lx, ly = x, y end
    if corner then local x, y = screen(corner[1], corner[2]); box(x, y, 3, 0xFFFFFF) end
    for id, c in pairs(o.contacts) do
      local x, y = screen(c.x, c.z)
      if box(x, y, 3, 0x101418) then box(x, y, 2, 0xFF4DE1) end
    end
    for name, q in pairs(o.drones) do
      if q.homeX then local x, y = screen(q.homeX, q.homeZ); if box(x, y, 3, 0x101418) then box(x, y, 2, 0x5CE07A) end end
      local x, y = screen(q.x, q.z)
      if q.yaw then line(x, y, x + math.sin(q.yaw) * 13, y - math.cos(q.yaw) * 13, 0x101418, true); line(x, y, x + math.sin(q.yaw) * 12, y - math.cos(q.yaw) * 12, 0xFFFFFF) end
      if box(x, y, 5, 0x101418) then box(x, y, 4, 0xFFFFFF); box(x, y, 3, name == picked and 0xFF2A2A or 0x3AA0FF) end
    end
    -- panel
    gpu.filledRectangle(MW + 1, 1, PW, H, 0x171C24); gpu.filledRectangle(MW + 1, 1, 1, H, 0x39424F)
    local x = MW + 6
    if d then
      local old = (os.epoch("utc") - d.time) / 1000
      text(x, 3, d.from, 0xFFFFFF)
      text(x, 20, old > 10 and "no signal " .. round(old) .. "s" or d.x .. "  " .. d.z, old > 10 and 0xFF6A5A or 0xB9C4D2)
      text(x, 37, "Y " .. d.y .. (d.under and "  above " .. d.under or d.high and "  hills " .. d.high or ""), 0xB9C4D2)
      local len, px, pz = 0, d.x, d.z
      if d.plan then for i = 1, #d.plan, 2 do len = len + math.sqrt((d.plan[i] - px) ^ 2 + (d.plan[i + 1] - pz) ^ 2); px, pz = d.plan[i], d.plan[i + 1] end end
      text(x, 54, d.task == "hover" and (d.note == "home" and "at home" or "waiting here") or d.task == "home" and "going home" or d.task == "land" and "landing" or (d.task:find("silo") or d.task:find("pad")) and d.task or ("%.0f b/s  %d min"):format(d.speed or 0, math.ceil(len / 8 / 60)), 0xFFE11A)
      text(x, 71, #draft > 0 and "press START" or corner and "tap other corner" or mode == "bomb" and "tap a target" or mode == "route" and "tap points" or mode == "area" and "tap a corner" or d.note ~= "ready" and d.note or "tap = fly there", d.note ~= "ready" and #draft == 0 and 0xFF9A5A or 0x8794A6)
    else text(x, 3, "No drone yet", 0xB9C4D2) end
    for _, b in ipairs(buttons) do
      local on = b.on and b.on()
      gpu.filledRectangle(b.x, b.y, b.w, b.h, on and 0xD9A514 or b.colour or 0x2A323E)
      local t = type(b[1]) == "function" and b[1]() or b[1]
      -- one text size for a whole row
      local size = b.h >= 24 and 2 or 1
      for _, o in ipairs(b.row) do local n = type(o[1]) == "function" and o[1]() or o[1]; if gpu.getTextLength(n, 2, 1) > o.w - 2 then size = 1 end end
      local l = gpu.getTextLength(t, size, 1)
      gpu.drawText(math.max(b.x, round(b.x + (b.w - l) / 2)), math.max(b.y, round(b.y + (b.h - 11 * size) / 2)), t, on and 0x14181E or 0xE8EDF3, -1, size, 1)
    end
    gpu.sync()
  end

  function s.touch(x, y)
    for _, b in ipairs(buttons) do if x >= b.x and x < b.x + b.w and y >= b.y and y < b.y + b.h then b[2](); return end end
    if x > MW then return end
    local wx, wz = round(vx + (x - 1) * scale()), round(vz + (y - 1) * scale())
    if mode == "fly" then send({ { x = wx, z = wz } })
    elseif mode == "bomb" then draft = { { x = wx, z = wz } }
    elseif mode == "route" then draft[#draft + 1] = { x = wx, z = wz }
    elseif corner then s.area = { corner[1], corner[2], wx, wz }; draft = sweep(corner[1], corner[2], wx, wz, way); corner = nil
    else corner, draft = { wx, wz }, {} end
  end
  s.draw()
  return s
end

------------------------------------------------------------------------------------------- the base
local function base()
  local conf = load(CONF)
  if not conf or conf.mode ~= "base" then
    term.clear(); term.setCursorPos(1, 1)
    print("RECON BASE - first start")
    conf = { mode = "base", pass = ask("Password (same as the drone)"), names = {}, ignore = {} }
    save(CONF, conf); autostart("base")
  end
  local radio, ch = modem(), channel(conf.pass)
  if not radio then print("Put an ender modem on this computer.") return end
  radio.open(ch)
  local screen
  local function findScreen() screen = peripheral.find("monitor"); if screen then screen.setTextScale(1) end end
  findScreen()
  local alarm
  local drones, contacts, msg, helping = {}, load("recon.seen", {}), "Type help and press Enter", false
  local ground = loadGround()
  local station
  local HELP = {
    "goto X Z            fly there and wait", "patrol X Z RADIUS   circle around there", "sweep X1 Z1 X2 Z2 [ew|ns|diag]", "   back and forth over that area, then home",
    "bomb X Z [COUNT]    fly there, drop them, come home", "home, hover         fly back and land, stop here", "sethome             home is where the drone is now", "above N             blocks above the ground (60)",
    "silo TOP [X Z]      it lives in a silo: height of the door, middle of the shaft (silo off)", "name NR TEXT        give a player in the list a name", "ignore NR           don't report this player again", "clear               empty the list",
  }

  local function draw(t, h)
    local w = t.getSize()
    local function line(y, text, c)
      t.setCursorPos(1, y); if t.isColour() then t.setTextColour(c or colours.white) end
      t.clearLine(); t.write(tostring(text):sub(1, w))
    end
    local y = 1
    line(y, "RECON BASE", colours.yellow); y = y + 1
    if helping and t == term then
      for _, l in ipairs(HELP) do if y <= h then line(y, l, colours.lightBlue); y = y + 1 end end
      while y <= h do line(y, ""); y = y + 1 end
      return
    end
    for name, d in pairs(drones) do
      local old = (os.epoch("utc") - d.time) / 1000
      if y < h then line(y, ("%s  %s %d %d  %s m/s  %s%s"):format(name, d.x or "?", d.y or 0, d.z or 0, d.speed or "?",
        d.task == "route" and ("route " .. (d.leg or "?") .. "/" .. (d.legs or "?")) or d.task or "", old > 10 and "  NO SIGNAL " .. round(old) .. "s" or d.note ~= "ready" and "  " .. tostring(d.note) or ""), old > 10 and colours.red or colours.lime); y = y + 1 end
    end
    if not next(drones) then line(y, "No drone heard yet", colours.lightGrey); y = y + 1 end
    line(y, "Players seen:", colours.yellow); y = y + 1
    local list = {}
    for id, c in pairs(contacts) do c.id = id; list[#list + 1] = c end
    table.sort(list, function(a, b) return a.time > b.time end)
    for i, c in ipairs(list) do
      if y > h then break end
      local ago = (os.epoch("utc") - c.time) / 1000
      line(y, ("%d. %s  %d %d %d  %s ago"):format(i, conf.names[c.id] or "player " .. c.id:sub(1, 8), c.x, c.y, c.z, ago < 90 and round(ago) .. "s" or round(ago / 60) .. " min"), ago < 15 and colours.orange or colours.white); y = y + 1
    end
    while y <= h do line(y, ""); y = y + 1 end
    return list
  end
  local list = {}
  local input = ""
  local function show()
    local w, h = term.getSize()
    list = draw(term, h - 3) or list
    term.setCursorPos(1, h - 1); term.setTextColour(colours.lightGrey); term.clearLine(); term.write(tostring(msg):sub(1, w))
    term.setCursorPos(1, h); term.setTextColour(colours.white); term.clearLine(); term.write("> " .. input)
    if screen then local _, sh = screen.getSize(); draw(screen, sh) end
    term.setCursorPos(3 + #input, h); term.setCursorBlink(true)
  end
  local function order(t) t.recon = VERSION; t.pass = conf.pass; radio.transmit(ch, ch, t) end
  local function circle(x, z, r)
    local t = {}
    for i = 0, 7 do local a = i * math.pi / 4; t[#t + 1] = { x = x + r * math.sin(a), z = z - r * math.cos(a) } end
    return t
  end

  local function run(line)
    local a = {}; for part in line:gmatch("%S+") do a[#a + 1] = part end
    local n = function(i) return tonumber(a[i]) end
    helping, msg = false, "Type help and press Enter"
    local c = a[1]
    if c == "patrol" and n(2) and n(3) and n(4) then
      order({ order = "route", route = circle(n(2), n(3), math.max(20, n(4))), y = n(5), laps = n(6), loop = true, back = true }); msg = "Patrol sent"
    elseif c == "sweep" and n(5) then
      local r = sweep(n(2), n(3), n(4), n(5), a[6] or "ew"); order({ order = "route", route = r, back = true }); msg = "Sweep sent, " .. #r .. " points"
    elseif c == "bomb" and n(2) and n(3) then
      local k = math.max(1, math.min(64, math.floor(n(4) or 4))); order({ order = "route", route = { { x = n(2), z = n(3) } }, drop = k, back = true }); msg = "Sent, " .. k .. " to drop"
    elseif c == "silo" and (n(2) or a[2] == "off") then order({ order = "silo", top = n(2), x = n(3), z = n(4) }); msg = n(2) and "The door of its silo is at Y " .. n(2) or "No silo any more"
    elseif c == "goto" and n(2) and n(3) then order({ order = "route", route = { { x = n(2), z = n(3) } }, y = n(4) }); msg = "Sent"
    elseif c == "above" and n(2) then order({ order = "set", key = "above", value = math.max(15, n(2)) }); msg = "It will fly " .. math.max(15, n(2)) .. " above the ground"
    elseif c == "home" or c == "hover" or c == "sethome" then order({ order = c }); msg = "Sent: " .. c
    elseif c == "name" and list[n(2) or 0] and a[3] then conf.names[list[n(2)].id] = table.concat(a, " ", 3); save(CONF, conf); msg = "Named"
    elseif c == "ignore" and list[n(2) or 0] then local id = list[n(2)].id; conf.ignore[id] = true; contacts[id] = nil; save(CONF, conf); msg = "Ignored from now on"
    elseif c == "clear" then for id in pairs(contacts) do contacts[id] = nil end; conf.ignore = {}; if station then station.forget() end; save(CONF, conf); save("recon.seen", contacts); msg = "List cleared"
    elseif c then helping = true; msg = "Press Enter to go back" end
  end

  station = mapStation({ drones = drones, contacts = contacts, conf = conf, order = order, say = function(t) msg = t end })
  show()
  local timer = os.startTimer(1)
  local sentGround = {}
  while true do
    local e, a, b, c, m = os.pullEvent()
    if e == "modem_message" and type(m) == "table" and m.recon and m.pass == conf.pass and m.from then
      if m.kind == "status" then
        local old = drones[m.from]
        m.time = os.epoch("utc"); m.plan = old and old.plan; drones[m.from] = m
        if ground and m.ground ~= ground.id and (sentGround[m.from] or 0) < os.clock() - 20 then sentGround[m.from] = os.clock(); order({ order = "ground", to = m.from, data = ground.raw }) end
        if station then station.moved(m) end
      elseif m.kind == "plan" then if drones[m.from] then drones[m.from].plan = m.points end
      elseif m.kind == "seen" and not conf.ignore[m.id] then
        local new = not contacts[m.id] or m.time - contacts[m.id].time > 60000
        contacts[m.id] = { x = m.x, y = m.y, z = m.z, time = m.time }
        if new then
          save("recon.seen", contacts)
          peripheral.find("speaker", function(_, s) s.playNote("bell", 2, 12) end)
          for _, side in ipairs(rs.getSides()) do if not peripheral.isPresent(side) then rs.setOutput(side, true) end end
          alarm = os.startTimer(5)
        end
      end
      show()
    elseif e == "timer" and a == timer then timer = os.startTimer(1); show(); if station then station.draw() end
    elseif e == "tm_monitor_touch" and station then station.touch(b, c); show(); station.draw()
    elseif e == "timer" and a == alarm then for _, side in ipairs(rs.getSides()) do rs.setOutput(side, false) end
    elseif e == "char" then input = input .. a; show()
    elseif e == "paste" then input = input .. a; show()
    elseif e == "key" and a == keys.backspace then input = input:sub(1, -2); show()
    elseif e == "key" and (a == keys.enter or a == keys.numPadEnter) then local l = input; input = ""; run(l); show()
    elseif e == "peripheral" or e == "peripheral_detach" then
      findScreen()
      if not station or not peripheral.isPresent(station.name) then station = mapStation({ drones = drones, contacts = contacts, conf = conf, order = order, say = function(t) msg = t end }) end
      show()
    elseif e == "monitor_resize" or e == "term_resize" then show() end
  end
end

------------------------------------------------------------------------------------------- the door of a silo
local function silodoor()
  local conf = load(CONF)
  if not conf or conf.mode ~= "door" then
    term.clear(); term.setCursorPos(1, 1)
    print("SILO DOOR - first start")
    conf = { mode = "door", pass = ask("Password (same as the drone)") }
    print("Does your door close again by itself after a redstone pulse? Then type how many seconds it stays open (the drone needs 25). 0 = it is open as long as there is a signal.")
    conf.stay = math.max(0, tonumber(ask("Seconds", "0")) or 0)
    conf.takes = math.max(0, tonumber(ask("Seconds it needs to open", "3")) or 3)
    save(CONF, conf); autostart("door")
  end
  local radio, ch = modem(), channel(conf.pass)
  while not radio do print("Put an ender modem on this computer."); sleep(3); radio = modem() end
  radio.open(ch)
  local function signal(on) for _, side in ipairs(rs.getSides()) do rs.setOutput(side, on) end end
  signal(false)
  local opened, last, low, closed = nil, -99, nil, -99
  local function say(t) term.clear(); term.setCursorPos(1, 1); print("SILO DOOR"); print(t); 
    if peripheral.find("Create_SequencedGearshift") then print("MOVE THIS COMPUTER: a gearshift that touches a computer ignores redstone. Leave a gap and put redstone or a Redstone Link in between.")
    else print("Put a Redstone Link or redstone next to this computer.") end end
  say("closed")
  while true do
    local timer = os.startTimer(0.5)
    local e, a, _, _, m = os.pullEvent()
    os.cancelTimer(timer)
    local now = os.clock()
    if e == "modem_message" and type(m) == "table" and m.recon and m.pass == conf.pass and m.kind == "door" then
      if m.want == "open" then
        last = now
        -- a door that closes by itself: the next pulse only when it is closed again
        if not opened then opened = now; signal(true); low = conf.stay > 0 and now + 1 or nil; say("opening") end
      elseif conf.stay == 0 and opened then opened, closed = nil, now; signal(false); say("closed") end
      local left = not opened and 0 or conf.stay > 0 and opened + conf.takes + conf.stay - now or 999
      radio.transmit(ch, ch, { recon = VERSION, pass = conf.pass, from = "door", kind = "door-is", left = left, stay = conf.stay,
        open = opened and now >= opened + conf.takes and left > 0 or false, shut = not opened and now > closed + conf.takes + 1 })
    end
    if low and now > low then low = nil; signal(false) end
    if opened and conf.stay == 0 and now > last + 60 then opened, closed = nil, now; signal(false); say("closed") end
    if opened and conf.stay > 0 and now > opened + conf.stay + 2 * conf.takes + 2 then opened = nil; say("closed") end
  end
end

-- Something unexpected must not leave the drone hanging in the air without a pilot: write it down and start again.
local function keep(f)
  while true do
    local good, err = pcall(f)
    if good then return end
    if err == "Terminated" then error(err, 0) end
    printError(err)
    local h = fs.open("recon.err", "w"); if h then pcall(h.write, tostring(err)); pcall(h.close) end
    sleep(3)
  end
end

if args[1] == "drone" then keep(drone)
elseif args[1] == "base" then keep(base)
elseif args[1] == "door" then keep(silodoor)
else print("recon drone  - on the drone's computer"); print("recon base   - on the computer at home"); print("recon door   - on a computer that opens the door of a silo"); print("help recon   - how to build and fly it") end
