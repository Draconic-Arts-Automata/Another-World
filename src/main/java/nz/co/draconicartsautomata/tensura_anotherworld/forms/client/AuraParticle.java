package nz.co.draconicartsautomata.tensura_anotherworld.forms.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/**
 * An awakened form's aura: a wisp or mote that drifts up off the body, cycles through its four frames and fades. Light
 * ones (the Hero's) shine full-bright; dark ones (the Demon Lord's magicules) take the light around them.
 */
public class AuraParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    private final boolean bright;

    AuraParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites, boolean bright) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.bright = bright;
        xd = dx;
        yd = dy;
        zd = dz;
        friction = 0.94F;
        gravity = 0.0F;
        hasPhysics = false;
        lifetime = 18 + random.nextInt(14);
        quadSize = (bright ? 0.07F : 0.13F) + random.nextFloat() * 0.06F;
        setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        if (removed) return;
        setSpriteFromAge(sprites);
        float left = 1.0F - (float) age / lifetime;
        alpha = Math.min(1.0F, left * 2.0F);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    protected int getLightColor(float partialTick) {
        return bright ? 0xF000F0 : super.getLightColor(partialTick);
    }

    public record Provider(SpriteSet sprites, boolean bright) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
            return new AuraParticle(level, x, y, z, dx, dy, dz, sprites, bright);
        }
    }
}
