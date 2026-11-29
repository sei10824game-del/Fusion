package com.fusion.client.model;

import com.fusion.entity.MutantBeast;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Procedural, hand-keyed animation of the Mutant Beast. Every attack has its own choreography that is
 * lined up with the server-side timeline in {@link MutantBeast} (same tick numbers, plus entity-event markers).
 */
public class MutantBeastModel extends EntityModel<MutantBeast> {
    private final ModelPart root, body, head, armR, foreR, armL, foreL, ribsL, ribsR;
    private final ModelPart bow, bowUp, bowLow, strU, strL, nock;
    private final ModelPart[] leg = new ModelPart[4]; // fr fl br bl
    private final ModelPart[] ea = new ModelPart[4], ef = new ModelPart[4], eh = new ModelPart[4], eb = new ModelPart[4], ebU = new ModelPart[4], ebL = new ModelPart[4];

    public MutantBeastModel(ModelPart r) {
        root = r.getChild("root");
        body = root.getChild("body");
        head = body.getChild("head");
        ModelPart rib = body.getChild("ribcage");
        ribsL = rib.getChild("ribs_l");
        ribsR = rib.getChild("ribs_r");
        armR = body.getChild("arm_r"); foreR = armR.getChild("fore_r");
        armL = body.getChild("arm_l"); foreL = armL.getChild("fore_l");
        bow = foreR.getChild("bow");
        bowUp = bow.getChild("bow_up"); bowLow = bow.getChild("bow_low");
        strU = bow.getChild("bstr_u"); strL = bow.getChild("bstr_l"); nock = bow.getChild("nock_arrow");
        leg[0] = root.getChild("leg_fr"); leg[1] = root.getChild("leg_fl");
        leg[2] = root.getChild("leg_br"); leg[3] = root.getChild("leg_bl");
        for (int i = 0; i < 4; i++) {
            ea[i] = body.getChild("earm" + i);
            ef[i] = ea[i].getChild("eforearm" + i);
            eh[i] = ef[i].getChild("ehand" + i);
            eb[i] = eh[i].getChild("ebow" + i);
            ebU[i] = eb[i].getChild("ebstr_u" + i);
            ebL[i] = eb[i].getChild("ebstr_l" + i);
        }
    }

    // ------------------------------------------------------------------ keyframe helpers
    /** Smoothstep keyframes: kf(t, t0,v0, t1,v1, ...). */
    static float kf(float t, float... kv) {
        if (t <= kv[0]) return kv[1];
        for (int i = 0; i + 3 < kv.length; i += 2) {
            if (t <= kv[i + 2]) {
                float k = (t - kv[i]) / (kv[i + 2] - kv[i]);
                k = k * k * (3 - 2 * k);
                return kv[i + 1] + (kv[i + 3] - kv[i + 1]) * k;
            }
        }
        return kv[kv.length - 1];
    }

    private static void rot(ModelPart p, float x, float y, float z) { p.xRot = x; p.yRot = y; p.zRot = z; }

    /** Point the part's local +Y axis along d (model space) and stretch it to reach. */
    private static void point(ModelPart p, Vec3 d, float naturalLen, boolean stretch) {
        double len = d.length();
        if (len < 1.0E-3) return;
        p.xRot = (float) Math.asin(Mth.clamp(d.z / len, -1, 1));
        p.zRot = (float) Math.atan2(-d.x, d.y);
        p.yRot = 0;
        p.yScale = stretch ? Mth.clamp((float) (len / naturalLen), 1.0F, 3.2F) : 1.0F;
    }

    private static float ev(MutantBeast e, int k, float pt) {
        return e.evt[k] == 0 ? 9999F : e.tickCount + pt - e.evt[k];
    }

    // ------------------------------------------------------------------ main
    @Override
    public void setupAnim(MutantBeast e, float limbSwing, float limbAmt, float age, float netYaw, float pitch) {
        float pt = age - e.tickCount;
        int atk = e.getAttack();
        float t = e.attackTicks + pt;
        boolean ch = e.isCharged();
        float draw = e.getDraw() / 100F;
        float breathe = Mth.sin(age * 0.08F);

        // pose variables (defaults = walking / idle)
        float crouch = 0, bodyX = 0.14F + breathe * 0.015F, bodyY = 0, bodyZ = 0, bodyScale = 1, shake = 0;
        float headX = 0, headY = 0;
        float rax = -0.25F, ray = 0, raz = 0.12F, frx = -0.15F;
        float lax = -0.25F, lay = 0, laz = -0.12F, flx = -0.15F;
        float flare = 0;            // how wide the ender arms spread
        float legSplay = 0;         // crouch / tuck of the legs
        boolean bowAim = false;     // right arm holds the bow forward, left pulls string
        float bowPitch = 0;
        float armWave = 0;
        float ribOpen = 0;
        float airborne = 0;

        // walking
        float sw = limbSwing * 0.55F;
        float legAmp = Math.min(1F, limbAmt * 1.4F);
        float[] legX = {Mth.cos(sw) * 0.7F * legAmp, Mth.cos(sw + Mth.PI) * 0.7F * legAmp, Mth.cos(sw + Mth.PI) * 0.7F * legAmp, Mth.cos(sw) * 0.7F * legAmp};
        rax += Mth.cos(sw + Mth.PI) * 0.35F * legAmp;
        lax += Mth.cos(sw) * 0.35F * legAmp;
        bodyY += Mth.cos(sw) * 0.06F * legAmp;
        bodyZ += Mth.cos(sw) * 0.04F * legAmp;

        float slam = ev(e, 1, pt), jump = ev(e, 0, pt), fire = ev(e, 2, pt), punch = ev(e, 11 - 0, pt);
        punch = ev(e, 11, pt); // EVT_PUNCH 91 -> 11
        float smash = ev(e, 10, pt), eat = ev(e, 9, pt), roar = ev(e, 7, pt), grab = ev(e, 8, pt), blast = ev(e, 12, pt);
        float recoil = kf(fire, 0, 1, 10, 0);

        switch (atk) {
            case MutantBeast.LEAP -> {
                if (slam > 999F && jump > 999F) { // crouch
                    crouch = kf(t, 0, 0, 12, 15);
                    bodyX = kf(t, 0, 0.14F, 12, 0.55F);
                    rax = kf(t, 0, -0.25F, 12, -1.2F); lax = kf(t, 0, -0.25F, 12, -0.7F);
                    legSplay = crouch / 15F;
                    headX = -0.3F * (crouch / 15F);
                } else if (slam > 999F) { // in the air, shooting down
                    airborne = 1;
                    crouch = kf(jump, 0, 15, 3, -4);
                    bodyX = 0.5F; rax = -1.35F - 0.25F * recoil; raz = 0.1F;
                    lax = -1.1F; lay = -0.5F; flx = -1.2F; flare = 0.6F;
                    bowAim = true; bowPitch = 0.35F;
                    draw = ((t - 22F) % 3F) / 3F;
                    legSplay = -0.8F;
                } else { // landed: both fists hammer the ground
                    float s = slam;
                    rax = kf(s, 0, 0.5F, 6, 0.2F, 22, -0.25F);
                    lax = kf(s, 0, 0.5F, 6, 0.2F, 22, -0.25F);
                    raz = kf(s, 0, 0.5F, 22, 0.12F); laz = -raz;
                    bodyX = kf(s, 0, 0.8F, 6, 0.75F, 22, 0.14F);
                    crouch = kf(s, 0, 9, 4, 12, 22, 0);
                    headX = kf(s, 0, 0.3F, 22, 0);
                    legSplay = crouch / 15F;
                }
            }
            case MutantBeast.DEVOUR -> {
                bodyX = kf(t, 0, 0.14F, 10, 0.45F);
                rax = -0.5F; raz = 0.9F; lax = -0.5F; laz = -0.9F; frx = -0.6F; flx = -0.6F;
                flare = 0.4F;
                ribOpen = kf(t, 0, 0, 10, 1, 28, 1, 31, 0);
                if (eat < 1000F) { bodyX = 0.25F + 0.1F * Mth.sin(eat * 0.9F); headX = -0.35F; }
                if (t >= 50 && t < 58) { crouch = kf(t, 50, 0, 55, 16, 58, 14); legSplay = crouch / 15F; bodyX = 0.5F; }
                if (t >= 58 && smash > 999F) { // mid-jump with both fists overhead
                    airborne = 1; rax = lax = -2.9F; raz = 0.35F; laz = -0.35F; bodyX = -0.1F; headX = -0.2F;
                    legSplay = -0.6F; flare = 1;
                }
                if (smash < 1000F) { // hammer blow
                    rax = lax = kf(smash, 0, 0.6F, 14, 0.1F); raz = 0.2F; laz = -0.2F;
                    bodyX = kf(smash, 0, 0.9F, 14, 0.3F); headX = 0.3F; airborne = smash < 4 ? 1 : 0;
                    crouch = kf(smash, 4, 0, 8, 12, 24, 0); legSplay = crouch / 15F;
                }
            }
            case MutantBeast.QUAKE -> {
                if (punch > 999F) {
                    crouch = kf(t, 0, 0, 16, 7);
                    rax = kf(t, 0, -0.25F, 11, -3.1F, 16, -3.1F); raz = 0.5F;
                    lax = kf(t, 0, -0.25F, 11, -0.9F); lay = -0.4F;
                    bodyX = kf(t, 0, 0.14F, 12, -0.25F, 16, -0.25F);
                    legSplay = crouch / 15F; flare = 0.5F;
                } else {
                    rax = kf(punch, 0, 0.5F, 3, 0.5F, 20, -0.25F);
                    lax = -0.9F; lay = -0.4F;
                    bodyX = kf(punch, 0, 0.8F, 3, 0.8F, 20, 0.14F);
                    crouch = kf(punch, 0, 10, 20, 0); legSplay = crouch / 15F;
                    headX = 0.35F;
                }
            }
            case MutantBeast.ROAR -> {
                bodyX = kf(t, 0, 0.14F, 14, -0.45F, 20, 0.5F, 28, 0.35F, 44, 0.14F);
                headX = kf(t, 0, 0, 14, -0.7F, 20, 0.55F, 28, 0.3F, 44, 0);
                raz = kf(t, 0, 0.12F, 14, 1.3F, 40, 1.3F, 46, 0.12F); laz = -raz;
                rax = lax = kf(t, 0, -0.25F, 14, -0.6F, 44, -0.25F);
                flare = kf(t, 0, 0, 14, 1, 40, 1, 46, 0);
                shake = roar < 1000F ? Mth.sin(age * 2.5F) * 0.04F * kf(roar, 0, 1, 20, 0) : 0;
            }
            case MutantBeast.BURST, MutantBeast.MINI -> {
                bowAim = true;
                bodyX = 0.1F; bodyY = -0.45F;
                rax = -1.5F - 0.35F * recoil - 0.1F * draw; raz = 0.05F;
                ray = 0.35F;
                lax = -1.45F; lay = -0.6F - 0.2F * draw; laz = -0.2F; flx = -1.2F * draw - 0.3F;
                headY = 0.45F; headX = -0.1F;
                legSplay = 0.15F; crouch = 3F;
                flare = ch ? 0.5F : 0.2F;
            }
            case MutantBeast.CLONES -> {
                bowAim = true;
                bodyX = kf(t, 0, 0.14F, 12, -0.2F); bodyY = -0.2F;
                rax = kf(t, 0, -0.25F, 12, -2.35F) + 0.12F * Mth.sin(t * 0.3F); raz = 0.2F;
                lax = kf(t, 0, -0.25F, 12, -2.6F) + 0.3F * Mth.sin(t * 0.45F); laz = -0.5F;
                flx = -0.3F;
                bowPitch = 0.0F;
                headX = -0.35F;
                flare = kf(t, 0, 0, 12, 1);
                draw = Math.max(draw, 0.45F + 0.2F * Mth.sin(t * 0.4F));
            }
            case MutantBeast.BOMBARD -> {
                airborne = 1;
                rax = lax = -1.7F; raz = 0.25F; laz = -0.25F; bodyX = 0.7F; headX = 0.2F;
                legSplay = -0.5F; flare = 1;
                shake = Mth.sin(age * 3F) * 0.03F;
            }
            case MutantBeast.GRAB -> {
                bodyX = 0.3F; rax = -0.6F; raz = 0.8F; lax = -0.6F; laz = -0.8F;
                flare = 0.7F; headX = 0.1F;
            }
            case MutantBeast.MELEE -> {
                rax = kf(t, 0, -0.25F, 10, -3.0F, 12, 0.5F, 20, 0.5F, 30, -0.25F);
                raz = kf(t, 0, 0.12F, 10, 0.5F, 30, 0.12F);
                lax = kf(t, 0, -0.25F, 10, -0.9F, 30, -0.25F);
                bodyX = kf(t, 0, 0.14F, 10, -0.3F, 12, 0.8F, 20, 0.7F, 30, 0.14F);
                crouch = kf(t, 0, 0, 10, 2, 12, 9, 26, 0); legSplay = crouch / 15F;
            }
            case MutantBeast.TRANSFORM -> {
                bodyX = kf(t, 0, 0.14F, 14, 0.7F, 20, -0.4F, 60, -0.3F, 74, 0.14F);
                headX = kf(t, 0, 0, 14, 0.4F, 20, -0.8F, 60, -0.6F, 74, 0);
                raz = kf(t, 0, 0.12F, 20, 1.2F, 60, 1.2F, 74, 0.12F); laz = -raz;
                rax = lax = kf(t, 0, -0.25F, 20, -0.7F, 60, -0.7F, 74, -0.25F);
                flare = kf(t, 0, 0, 20, 1, 60, 1, 74, 0.3F);
                shake = Mth.sin(age * 3.0F) * 0.05F * kf(t, 0, 0.3F, 20, 1, 60, 1, 74, 0);
                bodyScale = 1 + 0.03F * Mth.sin(age * 1.5F);
            }
            case MutantBeast.REVIVE -> {
                float c = kf(t, 0, 0, 18, 1, 46, 1, 80, 0);
                crouch = 24 * c; legSplay = c * 1.2F;
                bodyX = kf(t, 0, 0.14F, 18, 1.1F, 46, 1.1F, 80, 0.14F);
                headX = kf(t, 0, 0, 18, 0.8F, 46, 0.8F, 80, 0);
                rax = lax = kf(t, 0, -0.25F, 18, 0.3F, 46, 0.3F, 80, -0.25F);
                raz = kf(t, 0, 0.12F, 18, 0.6F, 46, 0.6F, 80, 0.12F); laz = -raz;
                flare = kf(t, 0, 0, 18, -1, 46, -1, 56, 1, 80, 0);
                shake = t > 46 && t < 70 ? Mth.sin(age * 3F) * 0.03F : 0;
            }
            case MutantBeast.DEATH -> {
                float k = Mth.clamp(t / 80F, 0, 1);
                shake = Mth.sin(age * (2F + 4F * k)) * (0.02F + 0.1F * k);
                bodyScale = 1 + 0.08F * k * k + 0.03F * Mth.sin(age * 2F);
                bodyX = -0.1F - 0.3F * k; headX = -0.6F * k;
                raz = 0.5F + 0.9F * k; laz = -raz; rax = lax = -0.5F - 1.0F * k;
                flare = 1; legSplay = 0.4F * k; crouch = 6 * k;
                ribOpen = Mth.clamp(k * 2, 0, 1);
            }
            default -> {
                // idle sway
                rax += Mth.sin(age * 0.07F) * 0.03F; lax -= Mth.sin(age * 0.07F) * 0.03F;
                headY = 0;
            }
        }

        if (blast < 1000F) shake += Mth.sin(age * 4F) * 0.04F * kf(blast, 0, 1, 14, 0);

        // ------------------------------------------------------------------ apply: body
        root.y = 24 + crouch;
        body.xRot = bodyX; body.yRot = bodyY + shake; body.zRot = bodyZ;
        body.xScale = body.zScale = bodyScale; body.yScale = bodyScale;
        head.xRot = headX + pitch * Mth.DEG_TO_RAD * (bowAim ? 0.3F : 0.8F) - bodyX * 0.6F;
        head.yRot = headY + netYaw * Mth.DEG_TO_RAD * 0.6F - bodyY * 0.5F;
        ribsL.yRot = 0.9F * ribOpen; ribsR.yRot = -0.9F * ribOpen;
        ribsL.zRot = 0.25F * ribOpen; ribsR.zRot = -0.25F * ribOpen;

        // ------------------------------------------------------------------ arms
        rot(armR, rax, ray, raz); foreR.xRot = frx; foreR.yRot = 0; foreR.zRot = 0;
        rot(armL, lax, lay, laz); foreL.xRot = flx; foreL.yRot = 0; foreL.zRot = 0;
        if (bowAim) {
            foreR.xRot = -0.05F;
            armR.xRot -= bowPitch;
        }

        // ------------------------------------------------------------------ bow
        bow.xRot = Mth.HALF_PI;
        bow.yRot = 0;
        bow.zRot = 0;
        boolean bowVisible = true;
        bow.visible = bowVisible;
        float pull = bowAim ? draw : 0.15F;
        float zN = 4 + pull * 18;
        float ang = (float) Math.atan2(zN + 6, 32);
        float len = (float) Math.hypot(32, zN + 6);
        strU.xRot = ang; strU.yScale = len / 28F;
        strL.xRot = -ang; strL.yScale = len / 28F;
        nock.z = zN;
        nock.visible = bowAim && pull > 0.03F;
        bowUp.xRot = -0.25F * pull; bowLow.xRot = 0.25F * pull;

        // ------------------------------------------------------------------ legs
        for (int i = 0; i < 4; i++) {
            boolean front = i < 2;
            float side = (i % 2 == 0) ? -1 : 1;
            float splay = legSplay * (front ? -0.6F : 0.6F);
            leg[i].xRot = legX[i] + splay;
            leg[i].zRot = side * Math.abs(legSplay) * 0.35F;
            leg[i].yRot = 0;
            leg[i].y = -36 + (airborne > 0 ? -2 : 0);
        }

        // ------------------------------------------------------------------ ender arms
        float pitchCorr = 0;
        float bodyYaw = Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot) * Mth.DEG_TO_RAD;
        for (int i = 0; i < 4; i++) {
            boolean vis = e.armVisible(i);
            ea[i].visible = vis;
            if (!vis) continue;
            float side = (i % 2 == 0) ? -1 : 1;     // model-space x sign (even = entity's right = -x)
            float ph = age * 0.09F + i * 1.7F;
            float outer = i / 2;
            ModelPart a = ea[i], f = ef[i], h = eh[i];
            a.yScale = 1;
            float spread = 0.55F + 0.2F * outer + 0.45F * flare;
            Vec3 d = new Vec3(side * spread + 0.12F * Mth.sin(ph), -0.8F + 0.15F * flare + 0.1F * Mth.sin(ph * 1.3F), 0.45F + 0.15F * Mth.cos(ph));
            point(a, d, 70, false);
            f.xRot = 0.15F * Mth.sin(ph * 1.2F);
            f.zRot = side * (1.45F - 0.5F * flare + 0.12F * Mth.sin(ph));
            f.yRot = 0;
            h.zRot = side * (0.5F + 0.15F * Mth.sin(ph * 1.7F)); h.xRot = 0.2F * Mth.cos(ph);
            h.yRot = 0;

            int tid = e.getArmTarget(i);
            Entity tg = tid >= 0 ? e.level().getEntity(tid) : null;
            if (tg != null) {
                Vec3 rel = tg.getPosition(pt).add(0, tg.getBbHeight() * 0.5, 0).subtract(e.getPosition(pt));
                double fx = -Math.sin(bodyYaw), fz = Math.cos(bodyYaw), rx = -Math.cos(bodyYaw), rz = -Math.sin(bodyYaw);
                double fwd = rel.x * fx + rel.z * fz, rgt = rel.x * rx + rel.z * rz;
                Vec3 m = new Vec3(-rgt * 16, 24 - rel.y * 16, -fwd * 16);
                Vec3 pivot = new Vec3(side * (12 + 12 * outer), -52 + 12 * outer, 12);
                Vec3 dd = m.subtract(pivot);
                float reach = kf(Math.min(t, 10F), 0, 0.15F, 10, 1);
                if (atk == MutantBeast.NONE || t > 10 || atk == MutantBeast.GRAB) reach = 1;
                Vec3 blended = d.normalize().scale(dd.length()).lerp(dd, reach);
                point(a, blended, 72, true);
                f.zRot = side * 0.12F; f.xRot = 0; h.zRot = 0; h.xRot = 0.2F * Mth.sin(age * 0.8F);
            }

            // little bows on the arms (phase two)
            ModelPart b = eb[i];
            b.visible = ch;
            if (ch) {
                b.xRot = Mth.HALF_PI; b.yRot = 0; b.zRot = 0;
                float af = ev(e, 3 + i, pt);
                boolean volley = atk == MutantBeast.BURST || atk == MutantBeast.MINI;
                float p2 = af < 8 ? 0 : (volley && tg == null ? 0.7F : 0.1F);
                float zn = 4 + p2 * 10;
                float an = (float) Math.atan2(zn + 4, 20), ln = (float) Math.hypot(20, zn + 4);
                ebU[i].xRot = an; ebU[i].yScale = ln / 18F;
                ebL[i].xRot = -an; ebL[i].yScale = ln / 18F;
                if (af < 10) h.xRot += 0.5F * (1 - af / 10F);
            }
        }
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buf, int light, int overlay, float r, float g, float b, float a) {
        root.render(pose, buf, light, overlay, r, g, b, a);
    }
}
