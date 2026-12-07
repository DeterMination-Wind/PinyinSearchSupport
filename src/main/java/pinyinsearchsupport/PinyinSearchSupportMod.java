package pinyinsearchsupport;

import arc.Core;
import arc.Events;
import arc.util.Log;
import arc.util.Timer;
import mindustry.game.EventType.ClientLoadEvent;
import mindustry.gen.Icon;
import mindustry.mod.Mod;
import mindustry.ui.dialogs.SettingsMenuDialog;
import pinyinsearchsupport.ui.FieldDispatcher;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

import static mindustry.Vars.headless;
import static mindustry.Vars.ui;

public class PinyinSearchSupportMod extends Mod{
    public static final String keyEnabled   = "pss-enabled";
    public static final String keyFuzzy     = "pss-fuzzy";
    public static final String keyInitials  = "pss-initials";
    public static final String keyHeteronym = "pss-heteronym";
    public static final String keyDelayMs   = "pss-delay-ms";

    public static final int defaultDelayMs = 120;

    private final FieldDispatcher dispatcher = new FieldDispatcher();
    private final AtomicBoolean clientLoaded = new AtomicBoolean(false);
    private Timer.Task scanTask;

    public PinyinSearchSupportMod(){
        Events.on(ClientLoadEvent.class, e -> {
            if(headless) return;
            if(!clientLoaded.compareAndSet(false, true)) return;

            try{
                GithubUpdateCheck.applyDefaults();
                registerSettings();

                safeScan();
                scanTask = Timer.schedule(this::safeScan, 0.25f, 0.5f);

                GithubUpdateCheck.checkOnce();
            }catch(Throwable t){
                Log.warn("[PinyinSearchSupport] ClientLoadEvent init failed: @", t.getMessage());
            }
        });
    }

    public static boolean isChineseLocale(){
        Locale locale = Core.bundle != null ? Core.bundle.getLocale() : null;
        if(locale == null && Core.settings != null){
            String setting = Core.settings.getString("locale", "");
            if(setting != null && !setting.isEmpty() && !"default".equalsIgnoreCase(setting)){
                return setting.toLowerCase(Locale.ROOT).startsWith("zh");
            }
            locale = Locale.getDefault();
        }
        if(locale == null) return false;
        String lang = locale.getLanguage();
        return lang != null && lang.toLowerCase(Locale.ROOT).startsWith("zh");
    }

    public static boolean isEffectivelyEnabled(){
        if(Core.settings == null && Core.bundle == null) return true;
        boolean defaultEnabled = isChineseLocale();
        if(Core.settings != null && Core.settings.has(keyEnabled)){
            return Core.settings.getBool(keyEnabled, defaultEnabled);
        }
        return defaultEnabled;
    }

    private void safeScan(){
        if(!isEffectivelyEnabled() && !dispatcher.hasTrackedFields()) return;
        try{
            dispatcher.scan();
        }catch(Throwable t){
            Log.warn("[PinyinSearchSupport] scan tick failed: @", t.getMessage());
        }
    }

    private void registerSettings(){
        if(ui == null || ui.settings == null) return;
        ui.settings.addCategory("@pss.category", Icon.zoom, table -> {
            if(table == null) return;
            try{
                table.checkPref(keyEnabled, isChineseLocale());
                table.checkPref(keyFuzzy, true);
                table.checkPref(keyInitials, true);
                table.checkPref(keyHeteronym, true);
                table.sliderPref(keyDelayMs, defaultDelayMs, 0, 1500, 10, value -> value + " ms");
                table.checkPref(GithubUpdateCheck.enabledKey(), true);
                table.checkPref(GithubUpdateCheck.showDialogKey(), true);
            }catch(Throwable t){
                Log.warn("[PinyinSearchSupport] buildSettings failed: @", t.getMessage());
            }
        });
    }
}
