package com.example.scpfacility;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.block.BlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.ArmorStandEntity;
import net.minecraft.state.properties.BlockStateProperties;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TranslationTextComponent;

/** Looks through a camera. Only the client's viewpoint moves; the player stays where they are. */
public class CameraScreen extends Screen {
    private final BlockPos pos;
    private final ArmorStandEntity eye;
    private final float baseYaw;
    private float pan;
    private float tilt = 20;
    private float zoom = 1;
    private boolean night;
    private double oldGamma;

    private CameraScreen(BlockPos pos, String name, Direction facing) {
        super(new StringTextComponent(name));
        this.pos = pos;
        this.baseYaw = facing.toYRot();
        Minecraft mc = Minecraft.getInstance();
        this.eye = new ArmorStandEntity(mc.level, 0, 0, 0);
        double x = pos.getX() + 0.5 + facing.getStepX() * 0.48;
        double y = pos.getY() + 0.5 - eye.getEyeHeight();
        double z = pos.getZ() + 0.5 + facing.getStepZ() * 0.48;
        eye.setPos(x, y, z);
        eye.xo = eye.xOld = x;
        eye.yo = eye.yOld = y;
        eye.zo = eye.zOld = z;
        aim();
    }

    /** Opens the view if the camera is within the player's loaded area. */
    public static void open(BlockPos pos, String name) {
        Minecraft mc = Minecraft.getInstance();
        BlockState state = mc.level.getBlockState(pos);
        if (!(state.getBlock() instanceof CameraBlock)) {
            mc.player.displayClientMessage(new TranslationTextComponent("message.scpfacility.no_signal"), false);
            mc.setScreen(null);
            return;
        }
        CameraScreen screen = new CameraScreen(pos, name, state.getValue(BlockStateProperties.HORIZONTAL_FACING));
        mc.setScreen(screen);
        screen.oldGamma = mc.options.gamma;
        mc.setCameraEntity(screen.eye);
    }

    public float zoom() {
        return zoom;
    }

    private void aim() {
        float yaw = baseYaw + pan;
        eye.yRot = eye.yRotO = eye.yHeadRot = eye.yHeadRotO = yaw;
        eye.xRot = eye.xRotO = tilt;
    }

    private void turn(double dx, double dy) {
        pan = MathHelper.clamp(pan + (float) dx, -75, 75);
        tilt = MathHelper.clamp(tilt + (float) dy, -20, 75);
        aim();
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        turn(dx * 0.4 / zoom, dy * 0.4 / zoom);
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double amount) {
        zoom = MathHelper.clamp(zoom + (float) amount * 0.5F, 1, 5);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == 'N') {
            night = !night;
            minecraft.options.gamma = night ? 12 : oldGamma;
            return true;
        }
        if (key == 262) turn(5, 0);
        else if (key == 263) turn(-5, 0);
        else if (key == 264) turn(0, 5);
        else if (key == 265) turn(0, -5);
        else return super.keyPressed(key, scan, modifiers);
        return true;
    }

    @Override
    public void tick() {
        if (!(minecraft.level.getBlockState(pos).getBlock() instanceof CameraBlock) || !minecraft.player.isAlive()) onClose();
    }

    @Override
    public void removed() {
        minecraft.options.gamma = oldGamma;
        Entity player = minecraft.player;
        if (player != null) minecraft.setCameraEntity(player);
    }

    @Override
    public void render(MatrixStack stack, int mouseX, int mouseY, float partialTicks) {
        if (night) fill(stack, 0, 0, width, height, 0x3000FF50);
        for (int line = 0; line < height; line += 4) fill(stack, 0, line, width, line + 1, 0x18000000);
        drawString(stack, font, title, 8, 8, 0xFFFFFF);
        drawString(stack, font, "REC  x" + zoom, 8, 20, 0xFF5548);
        drawCenteredString(stack, font, new TranslationTextComponent("screen.scpfacility.camera_help"), width / 2, height - 14, 0xC0C8D0);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
