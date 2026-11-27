package net.multyfora.easyponders.ponder;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.ParticleArgument;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.multyfora.easyponders.EasyPonders;

public final class Particles {
    private Particles() {
    }

    public static ParticleOptions parse(String spec) {
        return parse(null, spec);
    }

    public static ParticleOptions parse(HolderLookup.Provider provider, String spec) {
        String trimmed = normalize(spec);
        if (trimmed.isEmpty()) {
            return ParticleTypes.SMOKE;
        }
        HolderLookup.Provider lookup = provider != null
                ? provider
                : RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        try {
            return ParticleArgument.readParticle(new StringReader(trimmed), lookup);
        } catch (CommandSyntaxException | RuntimeException e) {
            EasyPonders.LOGGER.warn("EasyPonders: particle '{}' could not be read ({}); using smoke",
                    trimmed, e.getMessage());
            return ParticleTypes.SMOKE;
        }
    }

    public static String normalize(String spec) {
        String trimmed = spec == null ? "" : spec.trim();
        if (trimmed.isEmpty()) {
            return "";
        }
        int cut = trimmed.length();
        for (char c : new char[]{'{', '[', ' '}) {
            int i = trimmed.indexOf(c);
            if (i >= 0 && i < cut) {
                cut = i;
            }
        }
        String head = trimmed.substring(0, cut);
        if (!head.contains(":")) {
            head = "minecraft:" + head;
        }
        return head + trimmed.substring(cut);
    }
}
