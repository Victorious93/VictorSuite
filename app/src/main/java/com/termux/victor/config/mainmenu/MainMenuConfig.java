package com.termux.victor.config.mainmenu;

import android.content.Context;

import com.termux.R;
import com.termux.victor.config.BaseConfig;
import com.termux.victor.config.mainmenu.config.PluginManagerClickConfig;
import com.termux.victor.config.mainmenu.config.CompanionAppsClickConfig;
import com.termux.victor.config.mainmenu.config.Hak5CompanionClickConfig;
import com.termux.victor.config.mainmenu.config.AdbShellRunClickConfig;
import com.termux.victor.config.mainmenu.config.AiAgentsPackClickConfig;
import com.termux.victor.config.mainmenu.config.AiCliSetupClickConfig;
import com.termux.victor.config.mainmenu.config.ExtensionKitClickConfig;
import com.termux.victor.config.mainmenu.config.AndroidIdeClickConfig;
import com.termux.victor.config.mainmenu.config.ApkAnalysisClickConfig;
import com.termux.victor.config.mainmenu.config.BackupRestoreClickConfig;
import com.termux.victor.config.mainmenu.config.BeautificationSettingsClickConfig;
import com.termux.victor.config.mainmenu.config.BootCommandClickConfig;
import com.termux.victor.config.mainmenu.config.ChangBashClickConfig;
import com.termux.victor.config.mainmenu.config.ChangStartMsgClickConfig;
import com.termux.victor.config.mainmenu.config.ClearStyleClickConfig;
import com.termux.victor.config.mainmenu.config.CloseTurnNetworkAdbClickConfig;
import com.termux.victor.config.mainmenu.config.CommandDefinitionCLickConfig;
import com.termux.victor.config.mainmenu.config.CommonlyUsedSoftLinksDataClickConfig;
import com.termux.victor.config.mainmenu.config.ContainerSwitchClickConfig;
import com.termux.victor.config.mainmenu.config.DataMessageClickConfig;
import com.termux.victor.config.mainmenu.config.DefBashClickConfig;
import com.termux.victor.config.mainmenu.config.DockerCheckClickConfig;
import com.termux.victor.config.mainmenu.config.DownLoadClickConfig;
import com.termux.victor.config.mainmenu.config.FileBrowserClickConfig;
import com.termux.victor.config.mainmenu.config.FixEnvironmentalErrorClickConfig;
import com.termux.victor.config.mainmenu.config.FloatWindowsClickConfig;
import com.termux.victor.config.mainmenu.config.FontSettingsClickConfig;
import com.termux.victor.config.mainmenu.config.FtpDataClickConfig;
import com.termux.victor.config.mainmenu.config.FullScreenClickConfig;
import com.termux.victor.config.mainmenu.config.GitHubClickConfig;
import com.termux.victor.config.mainmenu.config.HeadscaleClickConfig;
import com.termux.victor.config.mainmenu.config.HideCommandClickConfig;
import com.termux.victor.config.mainmenu.config.HideX11KeyboardClickConfig;
import com.termux.victor.config.mainmenu.config.InstallModuleClickConfig;
import com.termux.victor.config.mainmenu.config.InstallX11ClickConfig;
import com.termux.victor.config.mainmenu.config.BlackArchLoginClickConfig;
import com.termux.victor.config.mainmenu.config.KaliLoginClickConfig;
import com.termux.victor.config.mainmenu.config.KeyDataClickConfig;
import com.termux.victor.config.mainmenu.config.LanguageClickConfig;
import com.termux.victor.config.mainmenu.config.MainMenuClickConfig;
import com.termux.victor.config.mainmenu.config.MyPcClickConfig;
import com.termux.victor.config.mainmenu.config.ShellBrokerClickConfig; // VictorSuite add
import com.termux.victor.config.mainmenu.config.RemoteShellClickConfig; // VictorSuite add
import com.termux.victor.config.mainmenu.config.MyUsedSoftLinksDataClickConfig;
import com.termux.victor.config.mainmenu.config.OnLineCommandClickConfig;
import com.termux.victor.config.mainmenu.config.OpenPathClickConfig;
import com.termux.victor.config.mainmenu.config.OpenTurnNetworkAdbClickConfig;
import com.termux.victor.config.mainmenu.config.ParrotLoginClickConfig;
import com.termux.victor.config.mainmenu.config.ParticleClickConfig;
import com.termux.victor.config.mainmenu.config.PhoneSmsClickConfig;
import com.termux.victor.config.mainmenu.config.PublicWarehouseClickConfig;
import com.termux.victor.config.mainmenu.config.QEMUClickConfig;
import com.termux.victor.config.mainmenu.config.ReleaseLinuxVersionClickConfig;
import com.termux.victor.config.mainmenu.config.RootForgeOpenClickConfig;
import com.termux.victor.config.mainmenu.config.VictorDraxOpenClickConfig;
import com.termux.victor.config.mainmenu.config.RemoteConnectionClickConfig;
import com.termux.victor.config.mainmenu.config.ScheduledTaskClickConfig;
import com.termux.victor.config.mainmenu.config.ShowCommandClickConfig;
import com.termux.victor.config.mainmenu.config.ShowX11KeyboardClickConfig;
import com.termux.victor.config.mainmenu.config.SnowflakeClickConfig;
import com.termux.victor.config.mainmenu.config.SwitchSourceClickConfig;
import com.termux.victor.config.mainmenu.config.TipsClickConfig;
import com.termux.victor.config.mainmenu.config.UbuntuLoginClickConfig;
import com.termux.victor.config.mainmenu.config.UnInstallClickConfig;
import com.termux.victor.config.mainmenu.config.VNCClickConfig;
import com.termux.victor.config.mainmenu.config.WebDataClickConfig;
import com.termux.victor.config.mainmenu.config.WebDataClickConfigImp;
import com.termux.victor.config.mainmenu.config.X11EnvironmentClickConfig;
import com.termux.victor.config.mainmenu.config.X11SettingsClickConfig;
import com.termux.victor.config.mainmenu.config.X86AlpineDataClickConfig;
import com.termux.victor.config.mainmenu.config.VsCommandKeyClickConfig;
import com.termux.victor.config.mainmenu.config.VsSettingsClickConfig;
import com.termux.victor.config.mainmenu.config.VsBBsClickConfig;
import com.termux.victor.config.mainmenu.data.MainMenuCategoryData;

import java.util.ArrayList;

public class MainMenuConfig implements BaseConfig {
    public static final int CODE_COMMON_FUNCTIONS = 0;
    public static final int CODE_X11_FEATURES = 1;
    public static final int CODE_BEAUTIFICATION_FUNCTION = 2;
    public static final int CODE_ONLINE_FEATURES = 3;
    public static final int CODE_VS_FEATURES = 4;
    public static final int CODE_VS_ROOT = 5;
    public static final int CODE_VS_ENGINE = 6;
    public static final int CODE_VS_CONFIG = 7;
    public static final int CODE_LINUX_LOGIN = 9;
    public static final int CODE_SUITE = 8;

    // 主页分类
    private static ArrayList<MainMenuCategoryData> MAIN_MENU_CATEGORY_DATAS = new ArrayList<>();

    public static void init(Context context) {
        // 常用功能
        ArrayList<MainMenuClickConfig> commonClicks = new ArrayList<>();
        // 切换源
        commonClicks.add(new TipsClickConfig());
        commonClicks.add(new SwitchSourceClickConfig());
        commonClicks.add(new ContainerSwitchClickConfig());
        commonClicks.add(new BackupRestoreClickConfig());
        commonClicks.add(new ReleaseLinuxVersionClickConfig());
        commonClicks.add(new QEMUClickConfig());
        commonClicks.add(new PluginManagerClickConfig());
        commonClicks.add(new CompanionAppsClickConfig());
        commonClicks.add(new Hak5CompanionClickConfig());
        commonClicks.add(new VsSettingsClickConfig());
        MAIN_MENU_CATEGORY_DATAS.add(new MainMenuCategoryData(context.getString(R.string.common_functions), CODE_COMMON_FUNCTIONS, commonClicks));

        // x11功能
        ArrayList<MainMenuClickConfig> x11Clicks = new ArrayList<>();
        x11Clicks.add(new X11SettingsClickConfig());
        x11Clicks.add(new ShowCommandClickConfig());
        x11Clicks.add(new HideCommandClickConfig());
        x11Clicks.add(new X11EnvironmentClickConfig());
        x11Clicks.add(new FixEnvironmentalErrorClickConfig());
        x11Clicks.add(new InstallX11ClickConfig());
        x11Clicks.add(new ShowX11KeyboardClickConfig());
        x11Clicks.add(new HideX11KeyboardClickConfig());
        x11Clicks.add(new VNCClickConfig());
        MAIN_MENU_CATEGORY_DATAS.add(new MainMenuCategoryData(context.getString(R.string.x11_features), CODE_X11_FEATURES, x11Clicks));

        // 美化/UI 功能
        ArrayList<MainMenuClickConfig> beautificationClicks = new ArrayList<>();
        beautificationClicks.add(new FloatWindowsClickConfig());
        beautificationClicks.add(new BeautificationSettingsClickConfig());
        beautificationClicks.add(new FontSettingsClickConfig());
        beautificationClicks.add(new FullScreenClickConfig());
        beautificationClicks.add(new SnowflakeClickConfig());
        beautificationClicks.add(new WebDataClickConfigImp());
        beautificationClicks.add(new ParticleClickConfig());
        beautificationClicks.add(new ClearStyleClickConfig());
        MAIN_MENU_CATEGORY_DATAS.add(new MainMenuCategoryData(context.getString(R.string.beautification_function), CODE_BEAUTIFICATION_FUNCTION, beautificationClicks));
        // 需要引擎
        ArrayList<MainMenuClickConfig> engineClicks = new ArrayList<>();
        engineClicks.add(new KeyDataClickConfig());
        engineClicks.add(new FileBrowserClickConfig());
        engineClicks.add(new X86AlpineDataClickConfig());
        MAIN_MENU_CATEGORY_DATAS.add(new MainMenuCategoryData(context.getString(R.string.vs_engine), CODE_VS_ENGINE, engineClicks));
        // ROOT 功能
        ArrayList<MainMenuClickConfig> rootClicks = new ArrayList<>();
        rootClicks.add(new OpenTurnNetworkAdbClickConfig());
        rootClicks.add(new CloseTurnNetworkAdbClickConfig());
        rootClicks.add(new DockerCheckClickConfig());
        MAIN_MENU_CATEGORY_DATAS.add(new MainMenuCategoryData(context.getString(R.string.vs_root_fun), CODE_VS_ROOT, rootClicks));

        // Linux login (proot-distro containers)
        ArrayList<MainMenuClickConfig> linuxLoginClicks = new ArrayList<>();
        linuxLoginClicks.add(new UbuntuLoginClickConfig());
        linuxLoginClicks.add(new KaliLoginClickConfig());
        linuxLoginClicks.add(new ParrotLoginClickConfig());
        linuxLoginClicks.add(new BlackArchLoginClickConfig());
        MAIN_MENU_CATEGORY_DATAS.add(new MainMenuCategoryData(context.getString(R.string.linux_login_group), CODE_LINUX_LOGIN, linuxLoginClicks));

        // 线上功能
        ArrayList<MainMenuClickConfig> onlineClicks = new ArrayList<>();
        onlineClicks.add(new OnLineCommandClickConfig());
        onlineClicks.add(new VsBBsClickConfig());
        onlineClicks.add(new DownLoadClickConfig());
        onlineClicks.add(new PublicWarehouseClickConfig());
        MAIN_MENU_CATEGORY_DATAS.add(new MainMenuCategoryData(context.getString(R.string.online_features), CODE_ONLINE_FEATURES, onlineClicks));

        // 配置文件
        ArrayList<MainMenuClickConfig> configClicks = new ArrayList<>();
        configClicks.add(new AdbShellRunClickConfig());
        configClicks.add(new VsCommandKeyClickConfig());
        configClicks.add(new DefBashClickConfig());
        configClicks.add(new ChangBashClickConfig());
        configClicks.add(new ChangStartMsgClickConfig());
        configClicks.add(new CommandDefinitionCLickConfig());
        configClicks.add(new BootCommandClickConfig());
        MAIN_MENU_CATEGORY_DATAS.add(new MainMenuCategoryData(context.getString(R.string.vs_menu_title_config), CODE_VS_CONFIG, configClicks));

        // ZT功能
        ArrayList<MainMenuClickConfig> vsFeaturesClicks = new ArrayList<>();
        vsFeaturesClicks.add(new InstallModuleClickConfig());
        vsFeaturesClicks.add(new FtpDataClickConfig());
        vsFeaturesClicks.add(new CommonlyUsedSoftLinksDataClickConfig());
        vsFeaturesClicks.add(new MyUsedSoftLinksDataClickConfig());
        vsFeaturesClicks.add(new UnInstallClickConfig());
        vsFeaturesClicks.add(new RemoteConnectionClickConfig());
        vsFeaturesClicks.add(new MyPcClickConfig());
        vsFeaturesClicks.add(new ShellBrokerClickConfig()); // VictorSuite add
        vsFeaturesClicks.add(new RemoteShellClickConfig()); // VictorSuite add
        vsFeaturesClicks.add(new HeadscaleClickConfig());
        vsFeaturesClicks.add(new ApkAnalysisClickConfig());
        vsFeaturesClicks.add(new AndroidIdeClickConfig());
        vsFeaturesClicks.add(new ExtensionKitClickConfig());
        vsFeaturesClicks.add(new AiCliSetupClickConfig());
        vsFeaturesClicks.add(new AiAgentsPackClickConfig());
        vsFeaturesClicks.add(new WebDataClickConfig());
        vsFeaturesClicks.add(new PhoneSmsClickConfig());
        vsFeaturesClicks.add(new ScheduledTaskClickConfig());
        vsFeaturesClicks.add(new OpenPathClickConfig());
        vsFeaturesClicks.add(new DataMessageClickConfig());
        vsFeaturesClicks.add(new LanguageClickConfig());
        vsFeaturesClicks.add(new GitHubClickConfig());
        MAIN_MENU_CATEGORY_DATAS.add(new MainMenuCategoryData(context.getString(R.string.vs_features), CODE_VS_FEATURES, vsFeaturesClicks));

        // RootForge (separate app, opened by intent)
        ArrayList<MainMenuClickConfig> suiteClicks = new ArrayList<>();
        suiteClicks.add(new RootForgeOpenClickConfig());
        MAIN_MENU_CATEGORY_DATAS.add(new MainMenuCategoryData(context.getString(R.string.rootforge_category), CODE_SUITE, suiteClicks));

        // VictorDrax (separate app, opened by intent)
        ArrayList<MainMenuClickConfig> victorDraxClicks = new ArrayList<>();
        victorDraxClicks.add(new VictorDraxOpenClickConfig());
        MAIN_MENU_CATEGORY_DATAS.add(new MainMenuCategoryData(context.getString(R.string.victordrax_category), CODE_SUITE, victorDraxClicks));
    }

    public static ArrayList<MainMenuCategoryData> getMainMenuCategoryDatas() {
        return MAIN_MENU_CATEGORY_DATAS;
    }
}
