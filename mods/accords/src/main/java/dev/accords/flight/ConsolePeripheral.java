package dev.accords.flight;

import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IPeripheral;
import dan200.computercraft.api.peripheral.PeripheralCapability;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** {@code peripheral.find("launch_console")}: the same buttons for a computer. */
public record ConsolePeripheral(LaunchConsoleBlockEntity console) implements IPeripheral {

    static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(PeripheralCapability.get(), FlightBlocks.LAUNCH_CONSOLE_BE.get(), (be, side) -> new ConsolePeripheral(be));
    }

    @Override
    public String getType() {
        return "launch_console";
    }

    @Override
    public boolean equals(IPeripheral other) {
        return other instanceof ConsolePeripheral p && p.console == this.console;
    }

    /** {@code setTarget(x, z)} aims at the ground, {@code setTarget(x, y, z)} at an exact spot. */
    @LuaFunction(mainThread = true)
    public final void setTarget(int x, int yOrZ, Optional<Integer> z) {
        this.console.setTarget(x, z.isPresent() ? yOrZ : null, z.orElse(yOrZ));
    }

    /** @return true, or false and the reason */
    @LuaFunction(mainThread = true)
    public final Object[] launch() {
        String no = this.console.launch();
        return no.isEmpty() ? new Object[]{true} : new Object[]{false, no};
    }

    @LuaFunction(mainThread = true)
    public final boolean abort() {
        return this.console.abort();
    }

    @LuaFunction(mainThread = true)
    public final Map<String, Object> getStatus() {
        CompoundTag t = this.console.status();
        Map<String, Object> map = new HashMap<>();
        for (String key : t.getAllKeys()) {
            Tag v = t.get(key);
            map.put(key, v instanceof NumericTag n ? v.getId() == Tag.TAG_BYTE ? (Object) (n.getAsByte() != 0) : (Object) n.getAsDouble() : v.getAsString());
        }
        return map;
    }
}
