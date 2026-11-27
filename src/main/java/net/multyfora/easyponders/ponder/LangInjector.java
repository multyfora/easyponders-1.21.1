package net.multyfora.easyponders.ponder;

import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.locale.Language;
import net.multyfora.easyponders.EasyPonders;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@OnlyIn(Dist.CLIENT)
public final class LangInjector {
    private static Field languageField;
    private static Constructor<ClientLanguage> languageCtor;
    private static boolean unavailable;

    private LangInjector() {
    }

    public static int inject(Map<String, String> entries) {
        if (entries.isEmpty() || unavailable) {
            return 0;
        }
        try {
            if (languageField == null) {
                languageField = I18n.class.getDeclaredField("language");
                languageField.setAccessible(true);
                languageCtor = ClientLanguage.class.getDeclaredConstructor(Map.class, boolean.class);
                languageCtor.setAccessible(true);
            }
            Language current = (Language) languageField.get(null);
            if (!(current instanceof ClientLanguage client)) {
                return -1;
            }
            Map<String, String> merged = new HashMap<>(client.getLanguageData());
            merged.putAll(entries);
            ClientLanguage replacement = languageCtor.newInstance(merged, client.isDefaultRightToLeft());
            languageField.set(null, replacement);
            return entries.size();
        } catch (ReflectiveOperationException e) {
            unavailable = true;
            EasyPonders.LOGGER.warn("EasyPonders: language injection unavailable; Ponder texts will show raw keys", e);
            return -1;
        } catch (RuntimeException e) {
            EasyPonders.LOGGER.warn("EasyPonders: language injection failed; will retry", e);
            return -1;
        }
    }

    public static int injectProjects(List<ProjectStore.LoadedProject> projects) {
        return inject(PonderLangKeys.entriesFor(projects));
    }
}
