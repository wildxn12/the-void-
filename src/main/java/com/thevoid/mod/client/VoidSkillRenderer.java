package com.thevoid.mod.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.thevoid.mod.TheVoidMod;
import com.thevoid.mod.VoidConfig;
import com.thevoid.mod.skill.VoidSkill;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.Random;

/** 3D voxel geometry drawn in the world: an opaque pass, then an additive glow pass. */
@Mod.EventBusSubscriber(modid = TheVoidMod.MOD_ID, value = Dist.CLIENT)
public final class VoidSkillRenderer {
    private static final float[][] FACES = {
            // corner indices, then brightness
            {4, 5, 7, 6, 1.0F}, {0, 2, 3, 1, 0.45F}, {0, 1, 5, 4, 0.7F},
            {2, 6, 7, 3, 0.7F}, {0, 4, 6, 2, 0.6F}, {1, 3, 7, 5, 0.6F}};
    private static BufferBuilder buffer;
    private static Matrix4f matrix;
    private static Vec3 camera;
    private static boolean glowPass;
    private static float detail;

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        if (VoidSkillClient.EFFECTS.isEmpty() && VoidSkillClient.pending == null) return;
        camera = event.getCamera().getPosition();
        matrix = event.getPoseStack().last().pose();
        detail = 0.35F + 0.65F * VoidConfig.PARTICLES.get().floatValue();
        float partial = event.getPartialTick();

        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.disableCull();
        for (int pass = 0; pass < 2; pass++) {
            glowPass = pass == 1;
            if (glowPass) {
                RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
                RenderSystem.depthMask(false);
            } else {
                RenderSystem.defaultBlendFunc();
                RenderSystem.depthMask(true);
            }
            buffer = Tesselator.getInstance().getBuilder();
            buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            for (VoidSkillClient.Effect e : VoidSkillClient.EFFECTS) draw(e, e.age + partial);
            if (VoidSkillClient.pending != null) preview();
            Tesselator.getInstance().end();
        }
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static void draw(VoidSkillClient.Effect e, float age) {
        Vec3 c = Vec3.atCenterOf(e.center).add(0, 0.6, 0);
        switch (e.skill) {
            case BURST -> burst(e, c, age);
            case COLLAPSE -> blackHole(e, c, age);
            case DOMAIN -> domain(e, c, age);
            case METEOR -> meteors(e, age);
            case BEAM -> beam(e, age);
            case OBLIVION -> oblivion(e, c, age);
        }
    }

    /** Cosmic Burst: walls of blocks erupting outward, a light pillar and flying shards. */
    private static void burst(VoidSkillClient.Effect e, Vec3 c, float age) {
        float fade = Math.max(0, 1 - age / e.skill.effectTicks);
        for (int wave = 0; wave < 3; wave++) {
            float t = (age - wave * 6) / 24F;
            if (t <= 0 || t >= 1) continue;
            double r = e.radius * 1.5 * (1 - (1 - t) * (1 - t));
            int n = (int) (56 * detail);
            for (int i = 0; i < n; i++) {
                double a = Math.PI * 2 * i / n;
                float h = (1 - t) * (i % 3 + 1) * 0.55F;
                double x = c.x + Math.cos(a) * r, z = c.z + Math.sin(a) * r;
                cube(x, c.y + h, z, 0.3F, age * 0.2F, 0.08F, 0F, 0.16F, 1F, false);
                cube(x, c.y + h * 2 + 0.4, z, 0.22F, -age * 0.2F, 0.6F, 0.15F, 1F, 1 - t, true);
            }
        }
        float pillar = Math.max(0, 1 - age / 30F);
        column(c, new Vec3(c.x, c.y + 40, c.z), 2.5F * pillar, 0.45F, 0.1F, 0.9F, 0.55F * pillar);
        column(c, new Vec3(c.x, c.y + 40, c.z), 0.7F * pillar, 0.95F, 0.8F, 1F, 0.9F * pillar);
        Random random = new Random(e.seed);
        for (int i = 0; i < 90 * detail; i++) {
            double a = random.nextDouble() * Math.PI * 2, speed = 0.2 + random.nextDouble() * 0.6;
            double up = 0.3 + random.nextDouble() * 0.9;
            cube(c.x + Math.cos(a) * speed * age, c.y + up * age - 0.02 * age * age, c.z + Math.sin(a) * speed * age,
                    0.14F, age * 0.3F + i, 0.7F, 0.3F, 1F, fade, true);
        }
    }

    /** Black Hole: black sphere, tilted accretion rings and blocks spiralling in. */
    private static void blackHole(VoidSkillClient.Effect e, Vec3 c, float age) {
        Vec3 h = c.add(0, 6, 0);
        float grow = Math.min(1F, age / 20F);
        float size = age < 90 ? 3F * grow : Math.max(0, 3F * (1 - (age - 90) / 6F));
        if (size > 0) {
            sphere(h, size, 0F, 0F, 0F, 1F, false);
            sphere(h, size * 1.12F, 0.5F, 0.1F, 0.9F, 0.35F, true);
            disk(h, size * 1.35F, size * 2.1F, age * 0.25F, 1F, 0.75F, 1F, 0.85F);
            disk(h, size * 2.1F, size * 3.6F, age * 0.17F, 0.55F, 0.1F, 0.95F, 0.5F);
        }
        Random random = new Random(e.seed);
        for (int i = 0; i < 160 * detail; i++) {
            double start = random.nextDouble() * Math.PI * 2, lag = random.nextDouble();
            double t = (age / 36.0 + lag) % 1.0; // 0 = outer edge, 1 = swallowed
            if (age > 90) break;
            double r = e.radius * (1 - t) * grow + size;
            double a = start + t * t * 9;
            double y = h.y - 6 * (1 - t) * (1 - t) + Math.sin(start * 3) * (1 - t) * 2;
            boolean lit = i % 4 == 0;
            cube(h.x + Math.cos(a) * r, y, h.z + Math.sin(a) * r, (float) (0.35 * (1 - t) + 0.08), (float) a * 3,
                    lit ? 0.6F : 0.07F, lit ? 0.2F : 0F, lit ? 1F : 0.14F, lit ? 0.9F : 1F, lit);
        }
        if (age > 90) { // implosion turns into a blast
            float t = (age - 90) / 20F;
            sphere(h, 1 + t * e.radius, 0.6F, 0.2F, 1F, 0.5F * Math.max(0, 1 - t), true);
            disk(h, t * e.radius * 1.8F, t * e.radius * 1.8F + 2, 0, 1F, 0.8F, 1F, Math.max(0, 1 - t));
        }
    }

    /** Domain: rotating lattice dome, perimeter pillars, orbit rings and a final implosion. */
    private static void domain(VoidSkillClient.Effect e, Vec3 c, float age) {
        float open = Math.min(1F, age / 40F);
        float close = age < 540 ? 1F : Math.max(0F, 1 - (age - 540) / 30F);
        double r = e.radius * (1 - Math.pow(1 - open, 3)) * close;
        if (r > 1 && VoidConfig.DOMAIN_FX.get()) {
            int meridians = (int) (24 * detail) + 6;
            for (int i = 0; i < meridians; i++) {
                double a = Math.PI * 2 * i / meridians + age * 0.006;
                for (int j = 0; j <= 16; j++) {
                    double v = Math.PI / 2 * j / 16;
                    float pulse = 0.5F + 0.5F * (float) Math.sin(age * 0.15F - j * 0.6F);
                    cube(c.x + Math.cos(a) * Math.cos(v) * r, c.y + Math.sin(v) * r, c.z + Math.sin(a) * Math.cos(v) * r,
                            0.35F + pulse * 0.45F, (float) a, 0.35F + pulse * 0.4F, 0.05F, 0.75F, 0.75F, true);
                }
            }
            for (int i = 0; i < 8; i++) {
                double a = Math.PI * 2 * i / 8 - age * 0.004;
                Vec3 foot = new Vec3(c.x + Math.cos(a) * r * 0.92, c.y - 1, c.z + Math.sin(a) * r * 0.92);
                for (int k = 0; k < 12; k++) {
                    cube(foot.x, foot.y + k * 1.6, foot.z, 0.8F, 0F, 0.06F, 0F, 0.12F, 1F, false);
                }
                column(foot, foot.add(0, 36, 0), 1.6F, 0.5F, 0.1F, 1F, 0.3F);
            }
            Vec3 core = c.add(0, Math.min(24, r * 0.5), 0);
            sphere(core, 3.5F * close * open, 0F, 0F, 0F, 1F, false);
            disk(core, 5F, 7F, age * 0.12F, 0.9F, 0.6F, 1F, 0.8F);
            disk(core, 9F, 13F, -age * 0.07F, 0.45F, 0.1F, 0.9F, 0.45F);
        }
        // Ground shockwaves of blocks, every 3 s.
        double wave = e.radius * ((age % 60) / 60.0) * close;
        int n = (int) (Math.min(120, wave * 4) * detail);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            cube(c.x + Math.cos(a) * wave, c.y + 0.3 + (i % 2) * 0.5, c.z + Math.sin(a) * wave,
                    0.4F, (float) a, 0.65F, 0.2F, 1F, 0.8F, true);
        }
        if (age > 570) {
            float t = (age - 570) / 30F;
            sphere(c, t * e.radius, 0.65F, 0.25F, 1F, 0.45F * Math.max(0, 1 - t), true);
            column(c, c.add(0, 80, 0), 6F * (1 - t), 0.9F, 0.7F, 1F, Math.max(0, 1 - t));
        }
    }

    /** Meteors: block clusters falling on a slant, trails, and a ring at each impact. */
    private static void meteors(VoidSkillClient.Effect e, float age) {
        for (int i = 0; i < e.impacts.size(); i++) {
            Vec3 hit = e.impacts.get(i);
            float left = e.impactTicks.get(i) - age;
            if (left > 24) continue;
            if (left > 0) {
                Vec3 pos = hit.add(left * 0.7, left * 1.8, left * 0.4);
                for (int k = 0; k < 7; k++) {
                    double dx = k == 1 ? 0.8 : k == 2 ? -0.8 : 0, dy = k == 3 ? 0.8 : k == 4 ? -0.8 : 0;
                    double dz = k == 5 ? 0.8 : k == 6 ? -0.8 : 0;
                    cube(pos.x + dx, pos.y + dy, pos.z + dz, 0.55F, age * 0.3F, 0.09F, 0.01F, 0.16F, 1F, false);
                }
                cube(pos.x, pos.y, pos.z, 1.7F, -age * 0.2F, 0.55F, 0.1F, 1F, 0.35F, true);
                column(pos, pos.add(4.9, 12.6, 2.8), 0.6F, 0.6F, 0.2F, 1F, 0.5F);
                ring(hit, 2.5F, 0.6F, 0.15F, 1F, 0.8F); // warning marker
            } else if (left > -14) {
                float t = -left / 14F;
                ring(hit, 1 + t * 7, 0.8F, 0.4F, 1F, 1 - t);
                sphere(hit, 1 + t * 3, 0.6F, 0.2F, 1F, 0.6F * (1 - t), true);
                column(hit, hit.add(0, 14, 0), 1.2F * (1 - t), 0.85F, 0.6F, 1F, 1 - t);
            }
        }
    }

    /** Annihilation Ray: white core, purple shell, black blocks twisting around it. */
    private static void beam(VoidSkillClient.Effect e, float age) {
        Vec3 look = e.end.subtract(Vec3.atCenterOf(e.center).add(0, 1.1, 0)).normalize();
        Vec3 from = Vec3.atCenterOf(e.center).add(0, 0.8, 0).add(look.scale(1.5));
        float power = age < 6 ? age / 6F : Math.max(0, Math.min(1, (e.skill.effectTicks - age) / 12F));
        column(from, e.end, 0.35F * power, 1F, 0.95F, 1F, 1F);
        column(from, e.end, 0.9F * power, 0.65F, 0.2F, 1F, 0.6F);
        column(from, e.end, 1.8F * power, 0.35F, 0.05F, 0.75F, 0.3F);
        sphere(from, 1.1F * power, 0.8F, 0.5F, 1F, 0.8F, true);
        sphere(e.end, 3F * power, 0F, 0F, 0F, 1F, false);
        sphere(e.end, 4F * power, 0.6F, 0.15F, 1F, 0.45F, true);
        Vec3 side = side(look), up = look.cross(side);
        double length = from.distanceTo(e.end);
        for (double d = 0; d < length; d += 0.9 / detail) {
            double a = d * 0.9 - age * 0.7;
            Vec3 p = from.add(look.scale(d)).add(side.scale(Math.cos(a) * 2 * power)).add(up.scale(Math.sin(a) * 2 * power));
            cube(p.x, p.y, p.z, 0.22F * power, (float) a, 0.07F, 0F, 0.14F, 1F, false);
        }
    }

    /** Oblivion: a flat wave, then every target breaks into cubes that drift away. */
    private static void oblivion(VoidSkillClient.Effect e, Vec3 c, float age) {
        if (age < 24) {
            float t = age / 24F;
            ring(c, e.radius * t, 0.85F, 0.7F, 1F, 1 - t);
            sphere(c, e.radius * t, 0.45F, 0.1F, 0.85F, 0.18F * (1 - t), true);
        }
        for (VoidSkillClient.Target target : e.targets) {
            Random random = new Random(e.seed + target.id);
            double w = target.box.getXsize(), h = target.box.getYsize();
            for (int i = 0; i < 110 * detail; i++) {
                double px = target.box.minX + random.nextDouble() * w, py = random.nextDouble();
                double pz = target.box.minZ + random.nextDouble() * w;
                // The top breaks away first, then lower pieces.
                float t = (age - 8 - (float) (1 - py) * 18) / 30F;
                if (t <= 0 || t >= 1) continue;
                double wind = t * t * (2 + random.nextDouble() * 3);
                boolean lit = i % 3 == 0;
                cube(px + wind, target.box.minY + py * h + t * t * 2.5, pz + wind * 0.4,
                        0.09F * (1 - t), age * 0.2F + i,
                        lit ? 0.75F : 0.05F, lit ? 0.45F : 0F, lit ? 1F : 0.08F, 1 - t, lit);
            }
        }
    }

    /** Each skill has its own outline shape. */
    private static void preview() {
        VoidSkill skill = VoidSkillClient.pending;
        Vec3 c = Vec3.atCenterOf(VoidSkillClient.pendingCenter).add(0, 0.7, 0);
        float r = Math.min(skill.radius, VoidSkillClient.maxRadius);
        if (skill == VoidSkill.BEAM) {
            net.minecraft.client.player.LocalPlayer player = net.minecraft.client.Minecraft.getInstance().player;
            if (player == null) return;
            Vec3 eye = player.getEyePosition();
            column(eye.add(player.getLookAngle().scale(2)).add(0, -0.4, 0),
                    eye.add(player.getLookAngle().scale(r)), 0.12F, 0.7F, 0.3F, 1F, 0.6F);
            return;
        }
        ring(c, r, 0.7F, 0.3F, 1F, 0.8F);
        if (skill == VoidSkill.COLLAPSE) sphere(c.add(0, 6, 0), 3F, 0.5F, 0.1F, 0.9F, 0.2F, true);
        if (skill == VoidSkill.METEOR) ring(c, r * 0.5F, 0.7F, 0.3F, 1F, 0.5F);
        if (skill == VoidSkill.BURST) ring(c.add(0, 2, 0), r * 0.7F, 0.7F, 0.3F, 1F, 0.5F);
        if (skill == VoidSkill.DOMAIN) column(c, c.add(0, r, 0), 0.3F, 0.7F, 0.3F, 1F, 0.6F);
    }

    // ----- shapes -----

    private static void vertex(Vec3 p, float r, float g, float b, float a) {
        buffer.vertex(matrix, (float) (p.x - camera.x), (float) (p.y - camera.y), (float) (p.z - camera.z))
                .color(r, g, b, a).endVertex();
    }

    private static void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, float r, float g, float bl, float alpha) {
        vertex(a, r, g, bl, alpha);
        vertex(b, r, g, bl, alpha);
        vertex(c, r, g, bl, alpha);
        vertex(d, r, g, bl, alpha);
    }

    /** A Minecraft-style block with shaded faces, spun around the vertical axis. */
    private static void cube(double x, double y, double z, float half, float spin,
                             float r, float g, float b, float a, boolean glow) {
        if (glow != glowPass || a <= 0 || half <= 0) return;
        double cos = Math.cos(spin) * half, sin = Math.sin(spin) * half;
        Vec3[] v = new Vec3[8];
        for (int i = 0; i < 8; i++) {
            int sx = (i & 1) == 0 ? -1 : 1, sz = (i & 2) == 0 ? -1 : 1, sy = (i & 4) == 0 ? -1 : 1;
            v[i] = new Vec3(x + sx * cos - sz * sin, y + sy * half, z + sx * sin + sz * cos);
        }
        for (float[] f : FACES) {
            quad(v[(int) f[0]], v[(int) f[1]], v[(int) f[2]], v[(int) f[3]], r * f[4], g * f[4], b * f[4], a);
        }
    }

    private static void sphere(Vec3 c, float radius, float r, float g, float b, float a, boolean glow) {
        if (glow != glowPass || a <= 0 || radius <= 0) return;
        for (int i = 0; i < 12; i++) {
            double v0 = Math.PI * i / 12 - Math.PI / 2, v1 = Math.PI * (i + 1) / 12 - Math.PI / 2;
            for (int j = 0; j < 20; j++) {
                double a0 = Math.PI * 2 * j / 20, a1 = Math.PI * 2 * (j + 1) / 20;
                quad(point(c, radius, v0, a0), point(c, radius, v0, a1),
                        point(c, radius, v1, a1), point(c, radius, v1, a0), r, g, b, a);
            }
        }
    }

    private static Vec3 point(Vec3 c, double radius, double v, double a) {
        return c.add(Math.cos(v) * Math.cos(a) * radius, Math.sin(v) * radius, Math.cos(v) * Math.sin(a) * radius);
    }

    /** Glowing, slightly tilted ring with alternating bright segments so rotation is visible. */
    private static void disk(Vec3 c, float inner, float outer, float spin, float r, float g, float b, float a) {
        if (!glowPass || a <= 0) return;
        for (int i = 0; i < 48; i++) {
            double a0 = Math.PI * 2 * i / 48 + spin, a1 = Math.PI * 2 * (i + 1) / 48 + spin;
            float alpha = a * (i % 6 < 3 ? 1F : 0.45F);
            quad(tilted(c, inner, a0), tilted(c, outer, a0), tilted(c, outer, a1), tilted(c, inner, a1),
                    r, g, b, alpha);
        }
    }

    private static Vec3 tilted(Vec3 c, double radius, double a) {
        return c.add(Math.cos(a) * radius, Math.cos(a) * radius * 0.22, Math.sin(a) * radius);
    }

    /** Flat glowing ring on the ground. */
    private static void ring(Vec3 c, float radius, float r, float g, float b, float a) {
        if (!glowPass || a <= 0) return;
        float width = 0.25F + radius * 0.02F;
        for (int i = 0; i < 64; i++) {
            double a0 = Math.PI * 2 * i / 64, a1 = Math.PI * 2 * (i + 1) / 64;
            quad(c.add(Math.cos(a0) * radius, 0, Math.sin(a0) * radius),
                    c.add(Math.cos(a0) * (radius + width), 0, Math.sin(a0) * (radius + width)),
                    c.add(Math.cos(a1) * (radius + width), 0, Math.sin(a1) * (radius + width)),
                    c.add(Math.cos(a1) * radius, 0, Math.sin(a1) * radius), r, g, b, a);
        }
    }

    private static Vec3 side(Vec3 direction) {
        Vec3 other = Math.abs(direction.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        return direction.cross(other).normalize();
    }

    /** Square-sided glowing beam between two points. */
    private static void column(Vec3 from, Vec3 to, float half, float r, float g, float b, float a) {
        if (!glowPass || a <= 0 || half <= 0) return;
        Vec3 direction = to.subtract(from).normalize();
        Vec3 s = side(direction).scale(half), u = direction.cross(s);
        Vec3[] offset = {s.add(u), u.subtract(s), s.add(u).scale(-1), s.subtract(u)};
        for (int i = 0; i < 4; i++) {
            Vec3 p = offset[i], q = offset[(i + 1) % 4];
            quad(from.add(p), from.add(q), to.add(q), to.add(p), r, g, b, a);
        }
    }

    // ----- mob fading and camera shake -----

    @SubscribeEvent
    public static void living(RenderLivingEvent.Pre<?, ?> event) {
        if (VoidSkillClient.isDissolved(event.getEntity().getId())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void camera(ViewportEvent.ComputeCameraAngles event) {
        float power = VoidSkillClient.shake;
        if (power < 0.02F || !VoidConfig.SCREEN_FX.get()) return;
        double time = System.currentTimeMillis() / 25.0;
        event.setPitch(event.getPitch() + (float) Math.sin(time * 1.3) * power * 1.6F);
        event.setRoll(event.getRoll() + (float) Math.sin(time) * power * 2.2F);
    }

    private VoidSkillRenderer() {}
}
