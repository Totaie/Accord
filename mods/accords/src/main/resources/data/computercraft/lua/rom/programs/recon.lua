-- recon: a scouting drone and its base station.   recon drone | recon base | help recon
-- The drone needs: this computer, 3 rotation speed controllers (left, right, lift), a plane radar, an ender modem.
local VERSION = "1"
local args = { ... }
local CONF = "recon.cfg"

local function load(name, default)
  if not fs.exists(name) then return default end
  local f = fs.open(name, "r"); local t = textutils.unserialize(f.readAll()); f.close()
  return t or default
end
local function save(name, t)
  local f = fs.open(name .. ".tmp", "w"); f.write(textutils.serialize(t)); f.close()
  fs.delete(name); fs.move(name .. ".tmp", name)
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
    print("On the ground. Glue the drone together, then hold right click on its Physics Assembler and push the mouse up. The program starts by itself.")
    return
  end
  local radio, ch = modem(), channel(conf.pass)
  if not radio then print("No ender modem on this computer.") return end
  radio.open(ch)

  local st = load("recon.state", { task = "hover" })
  local function pose()
    local p = sublevel.getLogicalPose()
    local f = p.orientation * vector.new(0, 0, -1)
    return p.position, math.atan2(f.x, -f.z), sublevel.getLinearVelocity(), sublevel.getAngularVelocity(), p.orientation * vector.new(0, 1, 0)
  end
  local function forward(yaw) return math.sin(yaw), -math.cos(yaw) end
  local pos = pose()
  if not st.home then st.home = { x = pos.x, y = pos.y, z = pos.z }; save("recon.state", st) end
  if not st.y then st.y = pos.y end

  -- Motors: three speed controllers, each with an engine and a propeller. Which one does what is found out by trying
  -- them once, so it doesn't matter how they were placed. A propeller at r rpm that already moves through the air at
  -- v blocks a second pushes with r - 10 v, so the speed for a wanted push can be worked out.
  local shifts = {}
  peripheral.find("Create_RotationSpeedController", function(n, p) shifts[#shifts + 1] = { name = n, p = p, sign = 1 } end)
  -- The one behind comes first: in our design that is the lift, which then holds the height while the others are tried.
  table.sort(shifts, function(x, y) if (x.name == "back") ~= (y.name == "back") then return x.name == "back" end return x.name < y.name end)
  local function rpm(m, r)
    r = math.max(-256, math.min(256, r)); r = r >= 0 and math.floor(r / 8 + 0.5) * 8 or -math.floor(-r / 8 + 0.5) * 8
    if m.rpm ~= r then m.p.setTargetSpeed(r * m.sign); m.rpm = r end
  end
  local air = 1  -- propellers push less in thin air
  local function push(m, force, speed) force = force / air; rpm(m, math.abs(force) < 2 and math.abs(speed) < 0.3 and 0 or force + 10 * speed) end
  local function allStop() for _, m in ipairs(shifts) do m.rpm = nil; rpm(m, 0) end end
  local motors = {}
  if #shifts < 3 then print("Found " .. #shifts .. " rotation speed controllers next to the computer, need 3 (left, right and lift).") return end
  local function limit(n, m) return math.max(-m, math.min(m, n)) end
  -- What the levitite's own friction holds back at a speed (strong when slow, weak when fast)
  local LEVITITE = conf.levitite or 4
  local function drag(v, slow, fast, total) return LEVITITE * 11 * (slow * math.exp(-total * total / 6) + fast) * v end

  -- Climbing speed. A balloon never lifts exactly the weight and lifts less the higher it is, so what the propeller has
  -- to add all the time ("trim") is found out while flying.
  local trim = 0
  local function climb(vy, v)
    local e = vy - v.y
    local force = 40 * e + trim + drag(vy, 2, 0.1, math.max(math.abs(vy), v:length()))
    if math.abs(force) < 240 or force * e < 0 then trim = limit(trim + 1.5 * e, 240) end
    push(motors.lift, limit(force, 250), v.y)
  end
  -- Waits, and stays at the same height meanwhile once the lift propeller is known.
  local function pause(t)
    for _ = 1, math.floor(t * 10 + 0.5) do
      if motors.lift then local _, _, v = pose(); climb(0, v) end
      sleep(0.1)
    end
  end
  local function learn()
    motors, trim = {}, 0
    allStop(); sleep(1)
    -- A balloon first has to fill. Wait until it is off the ground (or until nothing happens: then it hovers already).
    local from = pose()
    for _ = 1, 40 do
      local p, _, v = pose()
      if LEVITITE > 0 or (p - from):length() > 0.7 or v:length() > 1 then break end
      sleep(0.5)
    end
    for _, m in ipairs(shifts) do
      m.sign = 1
      -- Both ways round, twice. The difference is the propeller; what stays the same is the balloon or the wind.
      local _, yaw, v0, w0 = pose()
      local dv, dw, before
      local steady = true
      for try = 1, 2 do
        rpm(m, 64); pause(0.7)
        local _, _, v1, w1 = pose(); rpm(m, -64); pause(0.7)
        local _, _, v2, w2 = pose()
        dv, dw = (v1 - v0) - (v2 - v1), (w1 - w0) - (w2 - w1)
        if before and before:dot(dv) <= 0 then steady = false end
        before, v0, w0 = dv, v2, w2
      end
      rpm(m, 0)
      local fx, fz = forward(yaw)
      local up, ahead, turn = dv.y / 2, (dv.x * fx + dv.z * fz) / 2, dw.y / 2
      local flip
      if not steady or math.abs(up) + math.abs(ahead) < 0.05 then -- no engine power, or it was just leaving the ground
      elseif math.abs(up) > math.abs(ahead) then motors.lift = m; flip = up < 0
      else
        flip = ahead < 0
        -- pushing forward on the right side turns the nose left (a positive turn around the up axis)
        if (turn > 0) == (ahead > 0) then motors.right = m else motors.left = m end
      end
      if flip then m.sign = -1 end
      m.rpm = nil; rpm(m, 0); pause(0.4)
    end
    if motors.lift and motors.left and motors.right then return true end
    allStop()
    return false
  end
  local ok, note = false, "testing motors"
  print(conf.name .. ": testing motors...")

  local radar = peripheral.find("create_radar:plane_radar")
  local seen = {}
  local function send(t) t.recon = VERSION; t.pass = conf.pass; t.from = conf.name; radio.transmit(ch, ch, t) end

  local function dead()
    for _, m in ipairs(shifts) do if (m.rpm or 0) ~= 0 and m.p.getSpeed() == 0 then return true end end
  end

  local back = false
  local function goal()
    if st.task == "patrol" then return st.route[st.leg], 18
    elseif st.task == "home" or st.task == "land" then return st.home, 4
    elseif st.task == "goto" then return st.to, 6
    elseif st.task == "hover" then
      -- Stay at this place: go back when the drone has drifted away.
      local p = pose()
      if not st.at then st.at = { x = p.x, z = p.z }; back = false; save("recon.state", st) end
      local d = math.sqrt((st.at.x - p.x) ^ 2 + (st.at.z - p.z) ^ 2)
      if d > 5 then back = true elseif d < 1.5 then back = false end
      if back then return st.at, 1.5 end
    end
  end
  local function wrap(a) return (a + math.pi) % (2 * math.pi) - math.pi end

  -- Optical sensors, both optional: one looks ahead (hills), one looks down (height above the ground). Which is which is
  -- seen at the first climb: the one that looks down gets further from the ground.
  local eyes, reach, first = {}, 0, nil
  peripheral.find("optical_sensor", function(n, s)
    for _, range in ipairs { 64, 48, 32, 24, 15 } do if pcall(s.setRange, range) and s.getRange() == range then break end end
    eyes[#eyes + 1] = { name = n, s = s }; reach = math.max(reach, s.getRange())
  end)
  local function look(name)
    for _, e in ipairs(eyes) do if e.name == name then return e.s.hasHit() and e.s.getDistance() or nil end end
  end
  local function whichEye(p)
    if conf.below or #eyes == 0 then return end
    if not first or p.y < first.y then first = { y = p.y }; for _, e in ipairs(eyes) do first[e.name] = e.s.hasHit() and e.s.getDistance() or nil end end
    if p.y - first.y < 4 then return end
    for _, e in ipairs(eyes) do
      local d = e.s.hasHit() and e.s.getDistance()
      if d and first[e.name] and math.abs(d - first[e.name] - (p.y - first.y)) < 1.5 then conf.below = e.name end
    end
    for _, e in ipairs(eyes) do if e.name ~= conf.below then conf.ahead = e.name end end
    if conf.below or p.y - first.y > 12 then conf.below = conf.below or "none"; save(CONF, conf) end
  end

  local hillUntil, ground = 0, nil
  local function fly()
    while not ok do
      whichEye((pose()))
      ok = learn()
      note = ok and "ready" or motors.lift and "engines not running: put fuel in all three" or "can't lift off yet: burner on? fuel in all three engines?"
      print(note)
      if not ok then sleep(6) end
    end
    local top = conf.speed or 16
    -- It has to be able to stop within what the sensor sees.
    if conf.ahead or #eyes > 0 then top = math.min(top, math.sqrt(6 * math.max(1, reach - 5))) end
    while true do
      local p, yaw, v, w, up = pose()
      local to, near = goal()
      air = aero and math.max(0.2, aero.getAirPressure(p)) or 1
      local fx, fz = forward(yaw)
      local ahead = v.x * fx + v.z * fz
      local wantY, vf, turn = st.y, 0, 0
      whichEye(p)
      ground = look(conf.below)
      if to then
        local dx, dz = to.x - p.x, to.z - p.z
        local dist = math.sqrt(dx * dx + dz * dz)
        st.togo = round(dist)
        if st.task ~= "hover" then st.at = nil end
        if dist < near then
          if st.task == "patrol" then
            st.leg = st.leg % #st.route + 1
            if st.leg == 1 then st.laps = (st.laps or 0) + 1; if st.want and st.laps >= st.want then st.task = "home" end end
            save("recon.state", st)
          elseif st.task == "home" then st.task = "land"; save("recon.state", st)
          elseif st.task == "goto" then st.task = "hover"; save("recon.state", st) end
        end
        local fast = math.min(top, st.task == "patrol" and 6 + dist * 0.2 or dist * 0.3)
        local climbing = p.y < wantY - 8 and st.takeoff
        if not climbing then st.takeoff = nil end
        if climbing or (st.task == "land" and dist < 2) then fast = 0 end
        if st.task == "land" and dist < 5 then wantY = st.home.y end
        -- Aim where the push has to go: towards the target, and against any sideways drift.
        local ux, uz = dx / math.max(dist, 0.1), dz / math.max(dist, 0.1)
        local ax, az = ux * fast + 0.8 * (ux * fast - v.x), uz * fast + 0.8 * (uz * fast - v.z)
        if not st.takeoff and dist > 12 and conf.ahead then
          local d = look(conf.ahead)
          if d and d < 8 + ahead * 3.2 then hillUntil = os.clock() + 1.5; fast = math.min(fast, math.max(0, (d - 6) * 0.35)) end
          if os.clock() < hillUntil then wantY = math.max(wantY, p.y + 14); fast = math.min(fast, 5) end
          if ground and ground < 10 then wantY = math.max(wantY, p.y + 11 - ground) end
        end
        if fast > 0.5 then
          local err = wrap(math.atan2(ax, -az) - yaw)
          vf = fast * math.max(0, math.cos(err)) ^ 2
          turn = limit(err * 1.6, 0.9)
        end
      end
      -- Turning right is a negative turn around the up axis.
      local side = limit(40 * (turn + w.y), 36)
      local thrust = limit(25 * (vf - ahead) + drag(vf, 1.5, 0.05, math.max(vf, ahead)) + (vf > 2 and ahead < 3 and 40 or 0), 170)
      local ey = wantY - p.y
      local vy = math.abs(ey) < 0.5 and 0 or limit(ey * 0.25, 5)
      if up.y < 0.6 then thrust = 0 end
      climb(vy, v); push(motors.left, thrust / 2 + side, ahead); push(motors.right, thrust / 2 - side, ahead)
      st.tilt = up.y
      if st.task == "land" and wantY == st.home.y and math.abs(ey) < 1.2 and math.abs(v.y) < 0.5 then st.task = "hover"; st.y = st.home.y; save("recon.state", st); note = "home" end
      sleep(0.1)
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
    while true do
      local p, _, v = pose()
      if ok and dead() then note = "NO POWER, engines out of fuel" elseif note:find("NO POWER") then note = "ready" end
      send({ kind = "status", x = round(p.x), y = round(p.y), z = round(p.z), speed = round(math.sqrt(v.x * v.x + v.z * v.z) * 10) / 10,
        task = st.task, leg = st.leg, legs = st.route and #st.route, togo = st.togo, tilt = st.tilt and round(st.tilt * 100), note = note, radar = radar ~= nil,
        ground = ground and round(ground), trim = round(trim), hill = os.clock() < hillUntil or nil })
      sleep(2)
    end
  end

  local function listen()
    while true do
      local _, _, _, _, m = os.pullEvent("modem_message")
      if type(m) == "table" and m.recon and m.pass == conf.pass and m.order and (not m.to or m.to == conf.name) then
        note = "ready"; st.takeoff = true; st.at = nil
        if m.order == "patrol" then st.route, st.leg, st.laps, st.want, st.y, st.task = m.route, 1, 0, m.laps, m.y, "patrol"
        elseif m.order == "goto" then st.to, st.y, st.task = { x = m.x, z = m.z }, m.y or st.y, "goto"
        elseif m.order == "home" then st.task = "home"
        elseif m.order == "hover" then local p = pose(); st.y = p.y; st.task = "hover"
        elseif m.order == "sethome" then local p = pose(); st.home = { x = p.x, y = p.y, z = p.z } end
        save("recon.state", st)
      end
    end
  end
  parallel.waitForAny(function() while true do fly() end end, watch, report, listen)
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
  local HELP = {
    "patrol X Z RADIUS [HEIGHT] [LAPS]", "   fly a loop around X Z and look for players", "   height: above the hills (140 if left out)", "goto X Z [HEIGHT]   fly there and wait",
    "home                fly back and land", "hover               stop and wait here", "sethome             home is where the drone is now",
    "name NR TEXT        give a player in the list a name", "ignore NR           don't report this player again", "clear               empty the list",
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
        d.task == "patrol" and ("patrol " .. d.leg .. "/" .. d.legs) or d.task or "", old > 10 and "  NO SIGNAL " .. round(old) .. "s" or d.note ~= "ready" and "  " .. tostring(d.note) or ""), old > 10 and colours.red or colours.lime); y = y + 1 end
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

  local function run(line)
    local a = {}; for part in line:gmatch("%S+") do a[#a + 1] = part end
    local n = function(i) return tonumber(a[i]) end
    helping, msg = false, "Type help and press Enter"
    local c = a[1]
    if c == "patrol" and n(2) and n(3) and n(4) then
      local r, route = math.max(20, n(4)), {}
      for i = 0, 7 do local t = i * math.pi / 4; route[#route + 1] = { x = n(2) + r * math.sin(t), z = n(3) - r * math.cos(t) } end
      order({ order = "patrol", route = route, y = n(5) or 140, laps = n(6) }); msg = "Patrol sent"
    elseif c == "goto" and n(2) and n(3) then order({ order = "goto", x = n(2), z = n(3), y = n(4) }); msg = "Sent"
    elseif c == "home" or c == "hover" or c == "sethome" then order({ order = c }); msg = "Sent: " .. c
    elseif c == "name" and list[n(2) or 0] and a[3] then conf.names[list[n(2)].id] = table.concat(a, " ", 3); save(CONF, conf); msg = "Named"
    elseif c == "ignore" and list[n(2) or 0] then local id = list[n(2)].id; conf.ignore[id] = true; contacts[id] = nil; save(CONF, conf); msg = "Ignored from now on"
    elseif c == "clear" then contacts = {}; conf.ignore = {}; save(CONF, conf); save("recon.seen", contacts); msg = "List cleared"
    elseif c then helping = true; msg = "Press Enter to go back" end
  end

  show()
  local timer = os.startTimer(1)
  while true do
    local e, a, _, _, m = os.pullEvent()
    if e == "modem_message" and type(m) == "table" and m.recon and m.pass == conf.pass and m.from then
      if m.kind == "status" then m.time = os.epoch("utc"); drones[m.from] = m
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
    elseif e == "timer" and a == timer then timer = os.startTimer(1); show()
    elseif e == "timer" and a == alarm then for _, side in ipairs(rs.getSides()) do rs.setOutput(side, false) end
    elseif e == "char" then input = input .. a; show()
    elseif e == "paste" then input = input .. a; show()
    elseif e == "key" and a == keys.backspace then input = input:sub(1, -2); show()
    elseif e == "key" and (a == keys.enter or a == keys.numPadEnter) then local l = input; input = ""; run(l); show()
    elseif e == "peripheral" or e == "peripheral_detach" then findScreen(); show()
    elseif e == "monitor_resize" or e == "term_resize" then show() end
  end
end

if args[1] == "drone" then drone()
elseif args[1] == "base" then base()
else print("recon drone  - on the drone's computer"); print("recon base   - on the computer at home"); print("help recon   - how to build and fly it") end
