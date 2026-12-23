package dev.accords.client;

import dev.accords.flight.ConsolePayloads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** The launch console: X, Y and Z, one red button, and what the missile is doing. */
public final class LaunchScreen extends Screen {

    private static final int W = 256, H = 186;
    private static final int GOLD = 0xFFE2B258, INK = 0xFFF2E3C2, DIM = 0xFF9A917F, RED = 0xFFFF6A55, GREEN = 0xFF8FD98A;
    private static final String[] PHASES = {"", "boost", "cruise", "dive", "impact", "lost"};

    private final BlockPos pos;
    private CompoundTag status;
    private final EditBox[] fields = new EditBox[3];
    private Button launch, countdown, next;
    private int left, top, ticks, confirm;
    /** Typed since the server last heard about it. */
    private boolean dirty;
    private boolean filling;

    private LaunchScreen(BlockPos pos, CompoundTag status) {
        super(Component.translatable("block.accords.launch_console"));
        this.pos = pos;
        this.status = status;
    }

    public static void receive(BlockPos pos, boolean open, CompoundTag status) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof LaunchScreen screen && screen.pos.equals(pos)) {
            screen.status = status;
            screen.refresh();
        } else if (open) {
            mc.setScreen(new LaunchScreen(pos, status));
        }
    }

    @Override
    protected void init() {
        this.left = (this.width - W) / 2;
        this.top = (this.height - H) / 2;
        String[] old = new String[3];
        for (int i = 0; i < 3; i++) {
            old[i] = this.fields[i] != null ? this.fields[i].getValue() : !this.status.getBoolean("hasTarget") || i == 1 && this.status.getBoolean("ground") ? ""
                    : String.valueOf(this.status.getInt("xyz".substring(i, i + 1)));
        }
        this.filling = true;
        for (int i = 0; i < 3; i++) {
            int n = i;
            EditBox box = new EditBox(this.font, this.left + 24 + i * 78, this.top + 28, 60, 16, Component.literal("XYZ".substring(i, i + 1)));
            box.setMaxLength(40);
            box.setTextColor(INK & 0xFFFFFF);
            box.setValue(old[i]);
            box.setCursorPosition(0);
            box.setHighlightPos(0);
            if (i == 1) {
                box.setHint(Component.translatable("accords.launch.ground").withColor(0x6F6858));
            }
            box.setResponder(text -> typed(n, text));
            this.fields[i] = addRenderableWidget(box);
        }
        this.filling = false;
        this.next = addRenderableWidget(Button.builder(Component.translatable("accords.launch.next"), b -> send(ConsolePayloads.NEXT))
                .bounds(this.left + W - 62, this.top + 54, 50, 16).build());
        this.countdown = addRenderableWidget(Button.builder(Component.empty(), b -> send(ConsolePayloads.COUNTDOWN))
                .bounds(this.left + 12, this.top + H - 32, 100, 20).build());
        this.launch = addRenderableWidget(Button.builder(Component.empty(), b -> press())
                .bounds(this.left + 118, this.top + H - 32, W - 130, 20).build());
        setInitialFocus(this.fields[0]);
        refresh();
    }

    /** Pasting "100 64 -200" (or with commas) into any field fills all three; typing a space goes on to the next one. */
    private void typed(int field, String text) {
        if (this.filling) {
            return;
        }
        String[] parts = text.trim().split("[\\s,;]+");
        if (parts.length >= 2) {
            this.filling = true;
            this.fields[0].setValue(parts[0]);
            this.fields[1].setValue(parts.length > 2 ? parts[1] : "");
            this.fields[2].setValue(parts[parts.length > 2 ? 2 : 1]);
            this.filling = false;
        } else if (text.matches(".*[\\s,;]")) {
            this.filling = true;
            this.fields[field].setValue(parts[0]);
            this.filling = false;
            if (!parts[0].isEmpty()) {
                setFocused(this.fields[(field + 1) % 3]);
            }
        }
        this.dirty = true;
        this.confirm = 0;
        refresh();
    }

    private Integer number(int field) {
        try {
            return Mth.floor(Double.parseDouble(this.fields[field].getValue().trim()));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private boolean valid() {
        return number(0) != null && number(2) != null && (this.fields[1].getValue().isBlank() || number(1) != null);
    }

    private void press() {
        if (counting()) {
            send(ConsolePayloads.ABORT);
        } else if (this.confirm > 0) {
            this.confirm = 0;
            sendTarget();
            send(ConsolePayloads.LAUNCH);
        } else {
            sendTarget();
            this.confirm = 60;
            refresh();
        }
    }

    private boolean counting() {
        String s = this.status.getString("state");
        return s.equals("countdown") || s.equals("reading_ground");
    }

    private boolean busy() {
        String s = this.status.getString("state");
        return s.equals("settling") || s.equals("flying");
    }

    private void sendTarget() {
        this.dirty = false;
        if (valid()) {
            Integer y = number(1);
            PacketDistributor.sendToServer(new ConsolePayloads.Action(this.pos, ConsolePayloads.TARGET, number(0), y == null ? 0 : y, number(2), y != null));
        }
    }

    private void send(int what) {
        PacketDistributor.sendToServer(new ConsolePayloads.Action(this.pos, what, 0, 0, 0, false));
    }

    private void refresh() {
        if (this.launch == null) {
            return;
        }
        this.next.visible = this.status.getInt("missiles") > 1 && !busy() && !counting();
        this.countdown.active = !busy() && !counting();
        int seconds = this.status.getInt("countdown");
        this.countdown.setMessage(seconds == 0 ? Component.translatable("accords.launch.no_countdown") : Component.translatable("accords.launch.countdown", seconds));
        for (EditBox box : this.fields) {
            box.setEditable(!busy() && !counting());
        }
        if (counting()) {
            this.launch.active = true;
            this.launch.setMessage(Component.translatable("accords.launch.abort").withColor(RED & 0xFFFFFF));
        } else {
            this.launch.active = !busy() && valid() && this.status.getInt("missiles") > 0 && this.status.getString("problem").isEmpty();
            this.launch.setMessage(this.confirm > 0 ? Component.translatable("accords.launch.confirm").withColor(RED & 0xFFFFFF)
                    : Component.translatable("accords.launch.launch"));
        }
    }

    @Override
    public void tick() {
        this.ticks++;
        if (this.confirm > 0 && --this.confirm == 0) {
            refresh();
        }
        if (this.dirty && this.ticks % 20 == 0) {
            sendTarget();
        }
        if (this.ticks % (counting() || busy() ? 5 : 20) == 0) {
            send(ConsolePayloads.POLL);
        }
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            for (int i = 0; i < 3; i++) {
                if (this.fields[i].isFocused()) {
                    setFocused(this.fields[(i + 1) % 3]);
                    return true; // Enter goes to the next number and never launches
                }
            }
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void onClose() {
        if (this.dirty) {
            sendTarget();
        }
        send(ConsolePayloads.CLOSE);
        super.onClose();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        renderTransparentBackground(g);
        int x = this.left, y = this.top;
        g.fill(x - 2, y - 2, x + W + 2, y + H + 2, 0xFF2A1E0C);
        g.fill(x - 1, y - 1, x + W + 1, y + H + 1, 0xFFC4933B);
        g.fill(x, y, x + W, y + H, 0xFF6E4C1B);
        g.fill(x + 2, y + 2, x + W - 2, y + H - 2, 0xF0141210);
        for (int[] c : new int[][]{{x + 4, y + 4}, {x + W - 7, y + 4}, {x + 4, y + H - 7}, {x + W - 7, y + H - 7}}) {
            g.fill(c[0], c[1], c[0] + 3, c[1] + 3, 0xFFC4933B);
            g.fill(c[0] + 1, c[1] + 1, c[0] + 3, c[1] + 3, 0xFF6E4C1B);
        }
        g.fill(x + 10, y + 50, x + W - 10, y + H - 38, 0xFF0B0F0C);
        g.renderOutline(x + 10, y + 50, W - 20, H - 88, 0xFF3C3526);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        int x = this.left, y = this.top;
        g.drawString(this.font, this.title, x + 12, y + 11, GOLD, false);
        String typed = "XYZ";
        for (int i = 0; i < 3; i++) {
            g.drawString(this.font, typed.substring(i, i + 1), x + 14 + i * 78, y + 32, GOLD, false);
        }
        int lx = x + 16, ly = y + 56;
        String state = this.status.getString("state");
        if (counting() || state.equals("settling")) {
            Component big = state.equals("countdown") ? Component.literal(String.valueOf(Math.max(1, this.status.getInt("timer")))) : Component.translatable("accords.launch." + state);
            g.pose().pushPose();
            float scale = state.equals("countdown") ? 4 : 1.5F;
            g.pose().translate(x + W / 2F, y + 82, 0);
            g.pose().scale(scale, scale, 1);
            g.drawCenteredString(this.font, big, 0, -4, RED);
            g.pose().popPose();
            g.drawCenteredString(this.font, Component.translatable("accords.launch.stand_back"), x + W / 2, y + 112, DIM);
            return;
        }
        int phase = this.status.getInt("phase");
        if (state.equals("flying") || state.equals("down")) {
            String key = "accords.launch.phase." + PHASES[Mth.clamp(phase, 0, 5)];
            g.drawString(this.font, Component.translatable(key), lx, ly, phase == 4 ? GREEN : phase == 5 ? RED : GOLD, false);
            if (phase == 4 || phase == 5) {
                line(g, lx, ly + 12, "accords.launch.hit", DIM, this.status.getInt("atX"), this.status.getInt("atY"), this.status.getInt("atZ"), this.status.getInt("toGo"));
            } else {
                line(g, lx, ly + 12, "accords.launch.to_go", INK, this.status.getInt("toGo"), this.status.getInt("speed"), this.status.getInt("atY"));
                float done = 1 - Mth.clamp(this.status.getInt("toGo") / (float) Math.max(1, this.status.getInt("total")), 0, 1);
                int bar = W - 34;
                g.fill(lx, ly + 26, lx + bar, ly + 32, 0xFF2A251B);
                g.fill(lx, ly + 26, lx + (int) (bar * done), ly + 32, 0xFFE2B258);
            }
            ly += 38;
            if (state.equals("flying")) {
                return;
            }
        }
        // Standing by
        if (this.status.getInt("missiles") == 0) {
            g.drawString(this.font, Component.translatable("accords.launch.none"), lx, ly, INK, false);
            g.drawWordWrap(this.font, Component.translatable("accords.launch.none.help"), lx, ly + 12, W - 34, DIM);
        } else {
            boolean many = this.status.getInt("missiles") > 1;
            Component name = many ? Component.translatable("accords.launch.missile_of", this.status.getInt("index"), this.status.getInt("missiles"), this.status.getInt("away"))
                    : Component.translatable("accords.launch.missile", this.status.getInt("away"));
            g.drawString(this.font, name, lx, ly, INK, false);
            String problem = this.status.getString("problem");
            if (!problem.isEmpty()) {
                g.drawWordWrap(this.font, Component.translatable("accords.launch.no." + problem), lx, ly + 12, W - 34, RED);
            } else {
                line(g, lx, ly + 12, "accords.launch.range", DIM, this.status.getInt("range"));
                if (!state.equals("down")) {
                    line(g, lx, ly + 23, "accords.launch.fuel", DIM, this.status.getInt("burn"), this.status.getInt("steer"));
                    ly += 14;
                }
                if (this.status.getBoolean("hasTarget") && valid()) {
                    int d = this.status.getInt("distance"), r = this.status.getInt("range");
                    String key = d < 120 ? "too_near" : d > r ? "far" : "distance";
                    line(g, lx, ly + 23, "accords.launch." + key, d < 120 || d > r ? RED : GREEN, d);
                }
            }
        }
        String message = this.status.getString("message");
        if (!message.isEmpty() && !state.equals("down")) {
            g.drawString(this.font, Component.translatable("accords.launch.no." + message), lx, y + H - 50, RED, false);
        }
    }

    private void line(GuiGraphics g, int x, int y, String key, int color, Object... args) {
        g.drawString(this.font, Component.translatable(key, args), x, y, color, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
