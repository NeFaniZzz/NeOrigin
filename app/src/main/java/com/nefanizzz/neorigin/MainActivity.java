package com.nefanizzz.neorigin;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import java.util.Map;

import com.nefanizzz.neorigin.ui.Localization;
import com.nefanizzz.neorigin.ui.UiHelper;
import com.nefanizzz.neorigin.ui.screens.AboutPhoneScreen;
import com.nefanizzz.neorigin.ui.screens.AboutScreen;
import com.nefanizzz.neorigin.ui.screens.CenterMenuScreen;
import com.nefanizzz.neorigin.ui.screens.DynamicIslandScreen;
import com.nefanizzz.neorigin.ui.screens.GoogleSearchScreen;
import com.nefanizzz.neorigin.ui.screens.PowerMenuScreen;
import com.nefanizzz.neorigin.ui.screens.RootActionsScreen;
import com.nefanizzz.neorigin.ui.screens.SettingsScreen;
import com.nefanizzz.neorigin.ui.screens.SystemFontScreen;
import com.nefanizzz.neorigin.ui.screens.ShadeBlurScreen;
import com.nefanizzz.neorigin.ui.screens.ClockScreen;

public class MainActivity extends AppCompatActivity {

    public interface ImageCallback {
        void onImage(Uri uri);
    }

    public interface FontCallback {
        void onFont(Uri uri);
    }

    public interface ThemeCallback {
        void onTheme(Uri uri);
    }

    private static final int REQ_PICK_IMAGE = 1001;
    private static final int REQ_PICK_FONT = 1002;
    private static final int REQ_EXPORT_SETTINGS = 1003;
    private static final int REQ_IMPORT_SETTINGS = 1004;
    private static final int REQ_PICK_THEME = 1005;
    private ImageCallback mImageCallback;
    private FontCallback mFontCallback;
    private ThemeCallback mThemeCallback;

    private SharedPreferences mPrefs;

    // Root & Navigation
    private FrameLayout mBtnNavAction;
    private ImageView mIvNavActionIcon;
    private TextView mTvToolbarTitle;
    private LinearLayout mBadgeStatusToolbar;
    private View mDotStatusToolbar;
    private TextView mTextStatusToolbar;

    // Bottom Navigation
    private LinearLayout mBottomNavBar;
    private LinearLayout mTabBottomHome;
    private LinearLayout mTabBottomModules;
    private LinearLayout mTabBottomSettings;
    private ImageView mIvBottomHome;
    private ImageView mIvBottomModules;
    private ImageView mIvBottomSettings;
    private TextView mTvBottomHome;
    private TextView mTvBottomModules;
    private TextView mTvBottomSettings;

    // Screens
    private ScrollView mScreenHome;
    private ScrollView mScreenModules;
    private ScrollView mScreenSettings;
    private ScrollView mScreenIslandDetail;
    private ScrollView mScreenPowerDetail;
    private ScrollView mScreenCenterDetail;
    private ScrollView mScreenBannerDetail;
    private ScrollView mScreenActionsDetail;
    private ScrollView mScreenAboutDetail;
    private ScrollView mScreenGoogleDetail;
    private ScrollView mScreenFontDetail;
    private ScrollView mScreenShadeDetail;
    private ScrollView mScreenClockDetail;
    private ScrollView mScreenThemesDetail;

    // Containers
    private LinearLayout mContainerSettings;
    private LinearLayout mContainerIslandDetail;
    private LinearLayout mContainerPowerDetail;
    private LinearLayout mContainerCenterDetail;
    private LinearLayout mContainerBannerDetail;
    private LinearLayout mContainerActionsDetail;
    private LinearLayout mContainerAboutDetail;
    private LinearLayout mContainerGoogleDetail;
    private LinearLayout mContainerFontDetail;
    private LinearLayout mContainerShadeDetail;
    private LinearLayout mContainerClockDetail;
    private LinearLayout mContainerThemesDetail;

    // Home views
    private LinearLayout mCardOfflineStatus;
    private TextView mTvLinkAbout;
    private LinearLayout mCardOnlineStatus;
    private LinearLayout mLayoutAvailableModules;
    private LinearLayout mContainerQuickModules;

    // Modules views
    private LinearLayout mContainerModulesList;

    private static final class ModuleDef {
        final int screen;
        final int iconRes;
        final String titleKey;
        final String descKey;
        final String switchPrefKey;
        final boolean switchDefault;
        ModuleDef(int screen, int iconRes, String titleKey, String descKey, String switchPrefKey, boolean switchDefault) {
            this.screen = screen;
            this.iconRes = iconRes;
            this.titleKey = titleKey;
            this.descKey = descKey;
            this.switchPrefKey = switchPrefKey;
            this.switchDefault = switchDefault;
        }
    }

    private static final ModuleDef[] MODULES = {
            new ModuleDef(3, R.drawable.ic_island, "mod_island_title", "mod_island_desc", ConfigConstants.KEY_ISLAND_ENABLED, true),
            new ModuleDef(4, R.drawable.ic_power, "mod_power_title", "mod_power_desc", ConfigConstants.KEY_POWER_ENABLED, true),
            new ModuleDef(5, R.drawable.ic_center_menu, "mod_center_title", "mod_center_desc", ConfigConstants.KEY_CENTER_ENABLED, true),
            new ModuleDef(6, R.drawable.ic_banner, "mod_banner_title", "mod_banner_desc", ConfigConstants.KEY_ABOUT_PHONE_ENABLED, true),
            new ModuleDef(7, R.drawable.ic_terminal, "mod_actions_title", "mod_actions_desc", ConfigConstants.KEY_ACTIONS_ENABLED, true),
            new ModuleDef(9, R.drawable.ic_search, "mod_google_title", "mod_google_desc", ConfigConstants.KEY_GOOGLE_SEARCH_ENABLED, true),
            new ModuleDef(11, R.drawable.ic_font, "mod_font_title", "mod_font_desc", ConfigConstants.KEY_SYSTEM_FONT_ENABLED, false),
            new ModuleDef(12, R.drawable.ic_liquid_glass, "mod_shade_title", "mod_shade_desc", ConfigConstants.KEY_SHADE_BLUR_ENABLED, false),
            new ModuleDef(13, R.drawable.ic_clock, "mod_clock_title", "mod_clock_desc", ConfigConstants.KEY_CLOCK_SECONDS_ENABLED, false),
            new ModuleDef(14, R.drawable.ic_theme, "mod_customization_title", "mod_customization_desc", ConfigConstants.KEY_THEMES_ENABLED, true),
    };

    // (navigation drawer removed)

    // Screen State:
    // 0 = Home, 1 = Modules, 2 = Settings, 3 = Island, 4 = Power, 5 = CenterMenu, 6 = Banner, 7 = Actions, 8 = About, 9 = Google, 10 = Liquid, 11 = Font
    private static int sLastScreen = 0;
    private int mCurrentScreen = 0;
    private int mPreviousNavScreen = 0;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(Localization.wrapContext(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        mPrefs = getSharedPreferences(ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE);

        // Initialize localization & ModuleStatus
        Localization.init(this);
        ModuleStatus.init(this);

        // Apply saved theme mode
        SettingsScreen.applyTheme(mPrefs.getString(SettingsScreen.PREF_THEME, "dark"));

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initViews();
        applyLocalization();
        setupNavigation();
        setupModulesScreen();
        setupSettingsScreen();

        updateStatus();

        int targetScreen = mPrefs.getInt("last_screen", sLastScreen);
        if (savedInstanceState != null) {
            targetScreen = savedInstanceState.getInt("saved_screen", targetScreen);
        }
        showScreen(targetScreen);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("saved_screen", mCurrentScreen);
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateStatus();
    }

    private void initViews() {
        mBtnNavAction = findViewById(R.id.btn_nav_action);
        mIvNavActionIcon = findViewById(R.id.iv_nav_action_icon);
        mTvToolbarTitle = findViewById(R.id.tv_toolbar_title);
        mBadgeStatusToolbar = findViewById(R.id.badge_status_toolbar);
        mDotStatusToolbar = findViewById(R.id.dot_status_toolbar);
        mTextStatusToolbar = findViewById(R.id.text_status_toolbar);

        // Bottom nav
        mBottomNavBar = findViewById(R.id.bottom_nav_bar);
        mTabBottomHome = findViewById(R.id.tab_bottom_home);
        mTabBottomModules = findViewById(R.id.tab_bottom_modules);
        mTabBottomSettings = findViewById(R.id.tab_bottom_settings);
        mIvBottomHome = findViewById(R.id.iv_bottom_home);
        mIvBottomModules = findViewById(R.id.iv_bottom_modules);
        mIvBottomSettings = findViewById(R.id.iv_bottom_settings);
        mTvBottomHome = findViewById(R.id.tv_bottom_home);
        mTvBottomModules = findViewById(R.id.tv_bottom_modules);
        mTvBottomSettings = findViewById(R.id.tv_bottom_settings);

        mTvBottomHome.setText(Localization.get("nav_home"));
        mTvBottomModules.setText(Localization.get("nav_modules"));
        mTvBottomSettings.setText(Localization.get("nav_settings"));

        // Screens
        mScreenHome = findViewById(R.id.screen_home);
        mScreenModules = findViewById(R.id.screen_modules);
        mScreenSettings = findViewById(R.id.screen_settings);
        mScreenIslandDetail = findViewById(R.id.screen_island_detail);
        mScreenPowerDetail = findViewById(R.id.screen_power_detail);
        mScreenCenterDetail = findViewById(R.id.screen_center_detail);
        mScreenBannerDetail = findViewById(R.id.screen_banner_detail);
        mScreenActionsDetail = findViewById(R.id.screen_actions_detail);
        mScreenAboutDetail = findViewById(R.id.screen_about_detail);
        mScreenGoogleDetail = findViewById(R.id.screen_google_detail);
        mScreenFontDetail = findViewById(R.id.screen_font_detail);
        mScreenShadeDetail = findViewById(R.id.screen_shade_detail);
        mScreenClockDetail = findViewById(R.id.screen_clock_detail);
        mScreenThemesDetail = findViewById(R.id.screen_themes_detail);

        // Containers
        mContainerSettings = findViewById(R.id.container_settings);
        mContainerIslandDetail = findViewById(R.id.container_island_detail);
        mContainerPowerDetail = findViewById(R.id.container_power_detail);
        mContainerCenterDetail = findViewById(R.id.container_center_detail);
        mContainerBannerDetail = findViewById(R.id.container_banner_detail);
        mContainerActionsDetail = findViewById(R.id.container_actions_detail);
        mContainerAboutDetail = findViewById(R.id.container_about_detail);
        mContainerGoogleDetail = findViewById(R.id.container_google_detail);
        mContainerFontDetail = findViewById(R.id.container_font_detail);
        mContainerShadeDetail = findViewById(R.id.container_shade_detail);
        mContainerClockDetail = findViewById(R.id.container_clock_detail);
        mContainerThemesDetail = findViewById(R.id.container_themes_detail);

        // Home
        mCardOfflineStatus = findViewById(R.id.card_offline_status);
        mTvLinkAbout = findViewById(R.id.tv_link_about);
        mCardOnlineStatus = findViewById(R.id.card_online_status);
        mLayoutAvailableModules = findViewById(R.id.layout_available_modules);
        mContainerQuickModules = findViewById(R.id.container_quick_modules);

        // Modules
        mContainerModulesList = findViewById(R.id.container_modules_list);
    }

    private void setupNavigation() {
        mBtnNavAction.setOnClickListener(v -> {
            if (isDetailScreen()) {
                if (mCurrentScreen == 3 && DynamicIslandScreen.handleBackPressed(this, mContainerIslandDetail, mPrefs, this::notifySettingsChanged)) {
                    return;
                }
                showScreen(mPreviousNavScreen);
            }
        });

        // Bottom Nav Listeners
        mTabBottomHome.setOnClickListener(v -> showScreen(0));
        mTabBottomModules.setOnClickListener(v -> showScreen(1));
        mTabBottomSettings.setOnClickListener(v -> showScreen(2));

        // Home Links
        mTvLinkAbout.setOnClickListener(v -> showScreen(8));
        populateQuickModules();
    }

    private void checkAndOpenScreen(int screenIndex) {
        boolean canOpen = (screenIndex == 8) || ModuleStatus.isCoreActive(this) || ModuleStatus.isCoreInstalled(this);
        if (canOpen) {
            showScreen(screenIndex);
        } else {
            Toast.makeText(this, Localization.get("core_activate_prompt"), Toast.LENGTH_SHORT).show();
        }
    }

    private void setupModulesScreen() {
        // Module cards (home + list) are generated from the MODULES registry.
        populateModulesList(true);
    }

    private void populateQuickModules() {
        if (mContainerQuickModules == null) return;
        mContainerQuickModules.removeAllViews();
        for (ModuleDef def : MODULES) {
            final int screen = def.screen;
            View card = UiHelper.createModuleCard(
                    this, def.iconRes,
                    Localization.get(def.titleKey), Localization.get(def.descKey),
                    false, false, true,
                    v -> checkAndOpenScreen(screen), null);
            mContainerQuickModules.addView(card);
        }
    }

    private void populateModulesList(boolean enabled) {
        if (mContainerModulesList == null) return;
        mContainerModulesList.removeAllViews();
        for (ModuleDef def : MODULES) {
            final int screen = def.screen;
            final String prefKey = def.switchPrefKey;
            boolean checked = mPrefs.getBoolean(prefKey, def.switchDefault);
            View card = UiHelper.createModuleCard(
                    this, def.iconRes,
                    Localization.get(def.titleKey), Localization.get(def.descKey),
                    true, checked, enabled,
                    v -> checkAndOpenScreen(screen),
                    (btn, isChecked) -> {
                        mPrefs.edit().putBoolean(prefKey, isChecked).apply();
                        notifySettingsChanged();
                    });
            // Dim cards when the core is unavailable so it's visually clear nothing is active.
            card.setAlpha(enabled ? 1f : 0.45f);
            mContainerModulesList.addView(card);
        }
    }

    private void setupSettingsScreen() {
        SettingsScreen.build(this, mContainerSettings, mPrefs, () -> showScreen(8));
    }

    private void updateStatus() {
        boolean active = ModuleStatus.isCoreActive(this);
        boolean installed = ModuleStatus.isCoreInstalled(this);
        String ver = ModuleStatus.getCoreVersion(this);

        if (active) {
            mBadgeStatusToolbar.setBackgroundResource(R.drawable.bg_pill_active);
            mDotStatusToolbar.setBackgroundColor(getResources().getColor(R.color.accent_mint, null));
            mTextStatusToolbar.setText(Localization.get("core_active", ver));
            mTextStatusToolbar.setTextColor(getResources().getColor(R.color.accent_mint, null));

            mCardOfflineStatus.setVisibility(View.GONE);
            mTvLinkAbout.setVisibility(View.GONE);
            mCardOnlineStatus.setVisibility(View.VISIBLE);
            mLayoutAvailableModules.setVisibility(View.VISIBLE);
            updateMasterSwitches(true);

        } else if (installed) {
            // Core APK is installed, awaiting LSPosed activation or SystemUI reboot
            int amberColor = getResources().getColor(R.color.accent_amber, null);

            mBadgeStatusToolbar.setBackgroundResource(R.drawable.bg_pill_pending);
            mDotStatusToolbar.setBackgroundColor(amberColor);
            mTextStatusToolbar.setText(Localization.get("core_pending"));
            mTextStatusToolbar.setTextColor(amberColor);

            mCardOfflineStatus.setVisibility(View.VISIBLE);
            mTvLinkAbout.setVisibility(View.VISIBLE);
            mCardOnlineStatus.setVisibility(View.GONE);

            // Populate pending guidance
            setTextIfExists(R.id.tv_offline_title, Localization.get("status_pending_title", ver));
            setTextIfExists(R.id.tv_offline_sub, Localization.get("status_pending_sub"));
            setTextIfExists(R.id.tv_offline_desc, Localization.get("status_pending_desc"));
            setTextIfExists(R.id.tv_step1, Localization.get("status_step1_pending"));
            setTextIfExists(R.id.tv_step2, Localization.get("status_step2_pending"));
            setTextIfExists(R.id.tv_step3, Localization.get("status_step3_pending"));

            // Allow user to view and configure all modules
            mLayoutAvailableModules.setVisibility(View.VISIBLE);
            updateMasterSwitches(true);

        } else {
            // Core is NOT installed on the device
            mBadgeStatusToolbar.setBackgroundResource(R.drawable.bg_pill_inactive);
            mDotStatusToolbar.setBackgroundColor(getResources().getColor(R.color.accent_red, null));
            mTextStatusToolbar.setText(Localization.get("core_not_installed"));
            mTextStatusToolbar.setTextColor(getResources().getColor(R.color.accent_red, null));

            mCardOfflineStatus.setVisibility(View.VISIBLE);
            mTvLinkAbout.setVisibility(View.VISIBLE);
            mCardOnlineStatus.setVisibility(View.GONE);

            // Populate not-installed guidance
            setTextIfExists(R.id.tv_offline_title, Localization.get("status_offline_title"));
            setTextIfExists(R.id.tv_offline_sub, Localization.get("status_offline_sub"));
            setTextIfExists(R.id.tv_offline_desc, Localization.get("status_offline_desc"));
            setTextIfExists(R.id.tv_step1, Localization.get("status_step1"));
            setTextIfExists(R.id.tv_step2, Localization.get("status_step2"));
            setTextIfExists(R.id.tv_step3, Localization.get("status_step3"));

            mLayoutAvailableModules.setVisibility(View.GONE);
            updateMasterSwitches(false);

            if (isDetailScreen() && mCurrentScreen != 8) {
                showScreen(0);
            }
        }
    }

    private void updateMasterSwitches(boolean enabled) {
        // Regenerate the data-driven cards so switch states reflect current prefs and availability.
        populateQuickModules();
        populateModulesList(enabled);
    }

    private View getScreenView(int screenIndex) {
        switch (screenIndex) {
            case 0: return mScreenHome;
            case 1: return mScreenModules;
            case 2: return mScreenSettings;
            case 3: return mScreenIslandDetail;
            case 4: return mScreenPowerDetail;
            case 5: return mScreenCenterDetail;
            case 6: return mScreenBannerDetail;
            case 7: return mScreenActionsDetail;
            case 8: return mScreenAboutDetail;
            case 9: return mScreenGoogleDetail;
            case 11: return mScreenFontDetail;
            case 12: return mScreenShadeDetail;
            case 13: return mScreenClockDetail;
            case 14: return mScreenThemesDetail;
            default: return null;
        }
    }

    public void onLanguageChanged() {
        applyLocalization();
        updateStatus();
        showScreen(mCurrentScreen);
    }

    private void applyLocalization() {
        // Bottom nav
        if (mTvBottomHome != null) mTvBottomHome.setText(Localization.get("nav_home"));
        if (mTvBottomModules != null) mTvBottomModules.setText(Localization.get("nav_modules"));
        if (mTvBottomSettings != null) mTvBottomSettings.setText(Localization.get("nav_settings"));

        // Home offline card
        setTextIfExists(R.id.tv_offline_title, Localization.get("status_offline_title"));
        setTextIfExists(R.id.tv_offline_sub, Localization.get("status_offline_sub"));
        setTextIfExists(R.id.tv_offline_desc, Localization.get("status_offline_desc"));
        setTextIfExists(R.id.tv_step1, Localization.get("status_step1"));
        setTextIfExists(R.id.tv_step2, Localization.get("status_step2"));
        setTextIfExists(R.id.tv_step3, Localization.get("status_step3"));
        if (mTvLinkAbout != null) mTvLinkAbout.setText(Localization.get("link_about"));

        // Home online card
        setTextIfExists(R.id.tv_online_title, Localization.get("status_online_title"));
        setTextIfExists(R.id.tv_online_sub, Localization.get("status_online_sub"));

        // Home quick cards
        setTextIfExists(R.id.tv_hdr_available_modules, Localization.get("section_available_modules"));

        // Modules screen
        setTextIfExists(R.id.tv_hdr_modules, Localization.get("section_modules"));

        // Regenerate data-driven module cards so their localized text updates on language change
        populateQuickModules();
        populateModulesList(ModuleStatus.isCoreActive(this) || ModuleStatus.isCoreInstalled(this));
    }

    private void setTextIfExists(int viewId, String text) {
        TextView tv = findViewById(viewId);
        if (tv != null) {
            tv.setText(text);
        }
    }

    public void showScreen(int screenIndex) {
        final int fromScreen = mCurrentScreen;
        if (screenIndex != 0 && screenIndex != 2 && screenIndex != 8) {
            if (!ModuleStatus.isCoreInstalled(this) && !ModuleStatus.isCoreActive(this)) {
                Toast.makeText(this, Localization.get("core_activate_prompt"), Toast.LENGTH_SHORT).show();
                if (mCurrentScreen != 0) {
                    showScreen(0);
                }
                return;
            }
        }

        if (isNavScreen(mCurrentScreen)) {
            mPreviousNavScreen = mCurrentScreen;
        }

        mCurrentScreen = screenIndex;
        sLastScreen = screenIndex;
        if (mPrefs != null) {
            mPrefs.edit().putInt("last_screen", screenIndex).apply();
        }

        // Hide all screens
        mScreenHome.setVisibility(View.GONE);
        mScreenModules.setVisibility(View.GONE);
        mScreenSettings.setVisibility(View.GONE);
        mScreenIslandDetail.setVisibility(View.GONE);
        mScreenPowerDetail.setVisibility(View.GONE);
        mScreenCenterDetail.setVisibility(View.GONE);
        mScreenBannerDetail.setVisibility(View.GONE);
        mScreenActionsDetail.setVisibility(View.GONE);
        mScreenAboutDetail.setVisibility(View.GONE);
        if (mScreenGoogleDetail != null) mScreenGoogleDetail.setVisibility(View.GONE);
        if (mScreenFontDetail != null) mScreenFontDetail.setVisibility(View.GONE);
        if (mScreenShadeDetail != null) mScreenShadeDetail.setVisibility(View.GONE);
        if (mScreenClockDetail != null) mScreenClockDetail.setVisibility(View.GONE);
        if (mScreenThemesDetail != null) mScreenThemesDetail.setVisibility(View.GONE);

        // Nav button: back arrow on detail screens, hidden on top-level screens (no drawer anymore)
        if (isDetailScreen()) {
            mIvNavActionIcon.setImageResource(R.drawable.ic_arrow_back);
            mBtnNavAction.setVisibility(View.VISIBLE);
            mBottomNavBar.setVisibility(View.GONE);
        } else {
            mBtnNavAction.setVisibility(View.GONE);
            mBottomNavBar.setVisibility(View.VISIBLE);
        }

        // Reset bottom nav tabs styling
        updateBottomNavTabs(screenIndex);

        View targetView = getScreenView(screenIndex);

        switch (screenIndex) {
            case 0: // Home
                mTvToolbarTitle.setText(Localization.get("app_name"));
                break;
            case 1: // Modules
                mTvToolbarTitle.setText(Localization.get("nav_modules"));
                break;
            case 2: // Settings
                mTvToolbarTitle.setText(Localization.get("settings_title"));
                SettingsScreen.build(this, mContainerSettings, mPrefs, () -> showScreen(8));
                break;
            case 3: // Dynamic Island Detail
                mTvToolbarTitle.setText(Localization.get("island_title"));
                DynamicIslandScreen.build(this, mContainerIslandDetail, mPrefs, this::notifySettingsChanged);
                break;
            case 4: // PowerMenu++ Detail
                mTvToolbarTitle.setText(Localization.get("power_title"));
                PowerMenuScreen.build(this, mContainerPowerDetail, mPrefs, this::notifySettingsChanged);
                break;
            case 5: // CenterMenu++ Detail
                mTvToolbarTitle.setText(Localization.get("cm_title"));
                CenterMenuScreen.build(this, mContainerCenterDetail, mPrefs);
                break;
            case 6: // AboutPhone Detail
                mTvToolbarTitle.setText(Localization.get("about_phone_title"));
                AboutPhoneScreen.build(this, mContainerBannerDetail);
                break;
            case 7: // Root Actions Detail
                mTvToolbarTitle.setText(Localization.get("actions_title"));
                RootActionsScreen.build(this, mContainerActionsDetail);
                break;
            case 8: // About Detail
                mTvToolbarTitle.setText(Localization.get("nav_about"));
                AboutScreen.build(this, mContainerAboutDetail);
                break;
            case 9: // Google Search Detail
                mTvToolbarTitle.setText(Localization.get("google_title"));
                GoogleSearchScreen.build(this, mContainerGoogleDetail, mPrefs, this::notifySettingsChanged);
                break;
            case 11: // System Font Detail
                mTvToolbarTitle.setText(Localization.get("font_title"));
                SystemFontScreen.build(this, mContainerFontDetail, mPrefs, this::notifySettingsChanged);
                break;
            case 12: // Control Center Blur Detail
                mTvToolbarTitle.setText(Localization.get("shade_title"));
                ShadeBlurScreen.build(this, mContainerShadeDetail, mPrefs, this::notifySettingsChanged);
                break;
            case 13: // Status Bar Clock Detail
                mTvToolbarTitle.setText(Localization.get("clock_title"));
                ClockScreen.build(this, mContainerClockDetail, mPrefs, this::notifySettingsChanged);
                break;
            case 14: // NeCustomization Detail
                mTvToolbarTitle.setText(Localization.get("customization_title"));
                com.nefanizzz.neorigin.ui.screens.NeCustomizationScreen.build(this, mContainerThemesDetail, mPrefs, this::notifySettingsChanged);
                break;
        }

        // Smooth, direction-aware page transition animation
        if (targetView != null) {
            float startX;
            if (screenIndex > fromScreen) {
                // Navigating forward / deeper: slide in from the right
                startX = UiHelper.dp(this, 24);
            } else if (screenIndex < fromScreen) {
                // Navigating back: slide in from the left
                startX = -UiHelper.dp(this, 24);
            } else {
                // Same screen rebuilt: pure fade, no horizontal shift
                startX = 0f;
            }

            targetView.setVisibility(View.VISIBLE);
            targetView.setAlpha(0f);
            targetView.setTranslationX(startX);
            targetView.setTranslationY(startX == 0f ? UiHelper.dp(this, 10) : 0f);
            targetView.animate()
                    .alpha(1f)
                    .translationX(0f)
                    .translationY(0f)
                    .setDuration(230)
                    .setInterpolator(new DecelerateInterpolator(1.6f))
                    .start();
        }
    }

    private boolean isNavScreen(int screen) {
        return screen >= 0 && screen <= 2;
    }

    private boolean isDetailScreen() {
        return mCurrentScreen >= 3;
    }

    private void updateBottomNavTabs(int screenIndex) {
        int activeColor = getResources().getColor(R.color.accent_mint, null);
        int inactiveColor = getResources().getColor(R.color.text_secondary, null);

        mIvBottomHome.setColorFilter(screenIndex == 0 ? activeColor : inactiveColor);
        mTvBottomHome.setTextColor(screenIndex == 0 ? activeColor : inactiveColor);

        mIvBottomModules.setColorFilter(screenIndex == 1 ? activeColor : inactiveColor);
        mTvBottomModules.setTextColor(screenIndex == 1 ? activeColor : inactiveColor);

        mIvBottomSettings.setColorFilter(screenIndex == 2 ? activeColor : inactiveColor);
        mTvBottomSettings.setTextColor(screenIndex == 2 ? activeColor : inactiveColor);
    }

    public void pickImage(ImageCallback callback) {
        mImageCallback = callback;
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("image/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(Intent.createChooser(intent, "Выберите изображение"), REQ_PICK_IMAGE);
    }

    public void pickFontFile(FontCallback callback) {
        mFontCallback = callback;
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"font/*", "font/ttf", "font/otf", "application/x-font-ttf", "application/x-font-otf", "application/octet-stream"});
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(Intent.createChooser(intent, "Выберите шрифт (.ttf / .otf)"), REQ_PICK_FONT);
    }

    public void pickThemeFile(ThemeCallback callback) {
        mThemeCallback = callback;
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/zip", "application/x-zip-compressed", "application/octet-stream", "*/*"});
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(Intent.createChooser(intent, "Выберите тему (.itz / .zip)"), REQ_PICK_THEME);
    }


    public void exportSettings() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, "neorigin_settings.json");
        try {
            startActivityForResult(intent, REQ_EXPORT_SETTINGS);
        } catch (Throwable t) {
            Toast.makeText(this, Localization.get("backup_no_picker"), Toast.LENGTH_LONG).show();
        }
    }

    public void importSettings() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        try {
            startActivityForResult(intent, REQ_IMPORT_SETTINGS);
        } catch (Throwable t) {
            Toast.makeText(this, Localization.get("backup_no_picker"), Toast.LENGTH_LONG).show();
        }
    }

    private Map<String, Object> getAllSettingsWithDefaults() {
        Map<String, Object> map = new java.util.LinkedHashMap<>();
        // 1. Master Module Switches
        map.put(ConfigConstants.KEY_ISLAND_ENABLED, true);
        map.put(ConfigConstants.KEY_POWER_ENABLED, true);
        map.put(ConfigConstants.KEY_CENTER_ENABLED, true);
        map.put(ConfigConstants.KEY_ABOUT_PHONE_ENABLED, true);
        map.put(ConfigConstants.KEY_ACTIONS_ENABLED, true);
        map.put(ConfigConstants.KEY_GOOGLE_SEARCH_ENABLED, true);
        map.put(ConfigConstants.KEY_LIQUID_GLASS_ENABLED, false);
        map.put(ConfigConstants.KEY_SYSTEM_FONT_ENABLED, false);
        map.put(ConfigConstants.KEY_SHADE_BLUR_ENABLED, false);
        map.put(ConfigConstants.KEY_CLOCK_SECONDS_ENABLED, false);

        // 2. Power Menu
        map.put(ConfigConstants.KEY_POWER_SLIDER_ENABLED, true);
        map.put(ConfigConstants.KEY_POWER_SLIDER_TEXT, ConfigConstants.DEFAULT_POWER_SLIDER_TEXT);
        map.put(ConfigConstants.KEY_POWER_SLIDER_BELOW_REBOOT, false);
        map.put(ConfigConstants.KEY_POWER_LONG_PRESS_ENABLED, true);
        map.put("power_spacing_enabled", true);
        map.put("power_tint_enabled", true);

        // 3. Dynamic Island - Music & Downloads
        map.put(ConfigConstants.KEY_ISLAND_ALLOW_ALL, true);
        map.put(ConfigConstants.KEY_ISLAND_ALLOW_LOCKSCREEN, true);
        map.put(ConfigConstants.KEY_ISLAND_ENABLED_PACKAGES, ConfigConstants.getDefaultPlayersSet());
        map.put(ConfigConstants.KEY_ISLAND_CUSTOM_PACKAGES, "");
        map.put(ConfigConstants.KEY_ISLAND_MUSIC_BLACKLIST, "");
        map.put(ConfigConstants.KEY_ISLAND_DOWNLOADS_ENABLED, true);
        map.put(ConfigConstants.KEY_ISLAND_DOWNLOAD_ALL, true);
        map.put(ConfigConstants.KEY_ISLAND_DOWNLOAD_PACKAGES, ConfigConstants.getDefaultDownloadPackagesSet());
        map.put(ConfigConstants.KEY_ISLAND_DOWNLOAD_CUSTOM, "");
        map.put(ConfigConstants.KEY_ISLAND_DOWNLOAD_BLACKLIST, "");
        map.put(ConfigConstants.KEY_ISLAND_DOWNLOAD_PERCENT_OUTSIDE, false);
        map.put(ConfigConstants.KEY_ISLAND_DOWNLOAD_SPEED_PILL, true);
        map.put(ConfigConstants.KEY_ISLAND_DOWNLOAD_EXIT_ANIM, true);

        // 4. Dynamic Island - Visual Styles & Glows
        map.put(ConfigConstants.KEY_ISLAND_RING_STYLE, 0);
        map.put(ConfigConstants.KEY_ISLAND_RING_THICKNESS, 0);
        map.put(ConfigConstants.KEY_ISLAND_EDGE_GLOW_STYLE, 0);
        map.put(ConfigConstants.KEY_ISLAND_EDGE_GLOW_WIDTH, 0);
        map.put(ConfigConstants.KEY_ISLAND_EDGE_GLOW_EXPANDED, true);
        map.put(ConfigConstants.KEY_ISLAND_SPOT_GLOW_STYLE, 0);
        map.put(ConfigConstants.KEY_ISLAND_SPOT_GLOW_SIZE, 0);
        map.put(ConfigConstants.KEY_ISLAND_SPOT_GLOW_SPEED, 1);
        map.put(ConfigConstants.KEY_ISLAND_SPOT_GLOW_ONLY_MUSIC, false);
        map.put(ConfigConstants.KEY_ISLAND_SPOT_GLOW_EXPANDED, true);
        map.put(ConfigConstants.KEY_ISLAND_SPOT_GLOW_ALPHA, 75);
        map.put(ConfigConstants.KEY_AOD_MUSIC_COVER, false);

        // 5. Dynamic Island - System Events
        map.put(ConfigConstants.KEY_ISLAND_TIMERS_ENABLED, true);
        map.put(ConfigConstants.KEY_ISLAND_BLUETOOTH_ENABLED, true);
        map.put(ConfigConstants.KEY_ISLAND_FLASHLIGHT_ENABLED, true);
        map.put(ConfigConstants.KEY_ISLAND_CHARGING_ENABLED, true);
        map.put(ConfigConstants.KEY_ISLAND_CALLS_ENABLED, true);
        map.put(ConfigConstants.KEY_ISLAND_TAXI_ENABLED, true);
        map.put(ConfigConstants.KEY_ISLAND_SMS_OTP_ENABLED, true);
        map.put(ConfigConstants.KEY_ISLAND_LSPOSED_ENABLED, true);
        map.put(ConfigConstants.KEY_ISLAND_PRIVACY_ENABLED, true);

        // 6. Liquid Glass & Blur
        map.put(ConfigConstants.KEY_ENABLE_BLUR, false);
        map.put(ConfigConstants.KEY_ENABLE_LIQUID_GLASS, false);
        map.put(ConfigConstants.KEY_ENABLE_ISLAND_BLUR, false);
        map.put(ConfigConstants.KEY_RADIUS_SCALE, 100);
        map.put(ConfigConstants.KEY_ALPHA_SCALE, 100);
        map.put(ConfigConstants.KEY_BLUR_GLASS_OPACITY, 40);
        map.put(ConfigConstants.KEY_GLASS_BLUR_RADIUS_PX, 8);
        map.put(ConfigConstants.KEY_SHADE_BLUR_RADIUS, 150);

        // 7. Google Search & CTS
        map.put(ConfigConstants.KEY_GOOGLE_CTS_ENABLED, true);
        map.put(ConfigConstants.KEY_GOOGLE_CTS_HOME_HOLD, true);
        map.put(ConfigConstants.KEY_GOOGLE_CTS_GESTURE_HOLD, true);
        map.put(ConfigConstants.KEY_GOOGLE_POWER_ASSISTANT, true);

        // 8. App Interface Preferences
        map.put(SettingsScreen.PREF_THEME, "dark");
        map.put(SettingsScreen.PREF_LANG, Localization.LANG_RU);

        // Overlay with currently stored preferences
        if (mPrefs != null) {
            map.putAll(mPrefs.getAll());
        }
        return map;
    }

    private void writeSettingsTo(android.net.Uri uri) {
        try {
            org.json.JSONObject root = new org.json.JSONObject();
            Map<String, Object> allSettings = getAllSettingsWithDefaults();

            for (Map.Entry<String, Object> e : allSettings.entrySet()) {
                String key = e.getKey();
                Object v = e.getValue();
                if (key == null || v == null) continue;
                // Skip transient/core-status keys that must not be restored
                if (key.startsWith("core_") || "last_screen".equals(key)) continue;

                org.json.JSONObject item = new org.json.JSONObject();
                if (v instanceof Boolean) {
                    item.put("t", "b");
                    item.put("v", (Boolean) v);
                } else if (v instanceof Integer) {
                    item.put("t", "i");
                    item.put("v", (Integer) v);
                } else if (v instanceof Long) {
                    item.put("t", "l");
                    item.put("v", (Long) v);
                } else if (v instanceof Float) {
                    item.put("t", "f");
                    item.put("v", (Float) v);
                } else if (v instanceof Double) {
                    item.put("t", "f");
                    item.put("v", ((Double) v).floatValue());
                } else if (v instanceof String) {
                    item.put("t", "s");
                    item.put("v", (String) v);
                } else if (v instanceof java.util.Set) {
                    item.put("t", "ss");
                    org.json.JSONArray arr = new org.json.JSONArray();
                    for (Object o : (java.util.Set<?>) v) arr.put(String.valueOf(o));
                    item.put("v", arr);
                } else continue;
                root.put(key, item);
            }

            java.io.OutputStream os = getContentResolver().openOutputStream(uri, "w");
            if (os == null) throw new java.io.IOException("null stream");
            os.write(root.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            os.flush();
            os.close();
            Toast.makeText(this, Localization.get("backup_export_ok"), Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(this, Localization.get("backup_export_fail") + " " + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void readSettingsFrom(android.net.Uri uri) {
        try {
            java.io.InputStream is = getContentResolver().openInputStream(uri);
            if (is == null) throw new java.io.IOException("null stream");
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            is.close();
            org.json.JSONObject root = new org.json.JSONObject(new String(bos.toByteArray(), java.nio.charset.StandardCharsets.UTF_8));

            SharedPreferences.Editor ed = mPrefs.edit();
            java.util.Iterator<String> keys = root.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                if (key.startsWith("core_") || "last_screen".equals(key)) continue;

                Object raw = root.get(key);
                if (raw instanceof org.json.JSONObject) {
                    org.json.JSONObject item = (org.json.JSONObject) raw;
                    String t = item.optString("t", "");
                    if ("b".equals(t)) {
                        ed.putBoolean(key, item.optBoolean("v", false));
                    } else if ("i".equals(t)) {
                        ed.putInt(key, item.optInt("v", 0));
                    } else if ("l".equals(t)) {
                        ed.putLong(key, item.optLong("v", 0L));
                    } else if ("f".equals(t)) {
                        ed.putFloat(key, (float) item.optDouble("v", 0.0));
                    } else if ("ss".equals(t)) {
                        org.json.JSONArray arr = item.optJSONArray("v");
                        java.util.HashSet<String> set = new java.util.HashSet<>();
                        if (arr != null) {
                            for (int k = 0; k < arr.length(); k++) set.add(arr.getString(k));
                        }
                        ed.putStringSet(key, set);
                    } else {
                        ed.putString(key, item.optString("v", ""));
                    }
                } else if (raw instanceof Boolean) {
                    ed.putBoolean(key, (Boolean) raw);
                } else if (raw instanceof Integer) {
                    ed.putInt(key, (Integer) raw);
                } else if (raw instanceof Long) {
                    ed.putLong(key, (Long) raw);
                } else if (raw instanceof Double) {
                    ed.putFloat(key, ((Double) raw).floatValue());
                } else if (raw instanceof org.json.JSONArray) {
                    org.json.JSONArray arr = (org.json.JSONArray) raw;
                    java.util.HashSet<String> set = new java.util.HashSet<>();
                    for (int k = 0; k < arr.length(); k++) set.add(arr.getString(k));
                    ed.putStringSet(key, set);
                } else if (raw instanceof String) {
                    String str = (String) raw;
                    if ("true".equalsIgnoreCase(str)) {
                        ed.putBoolean(key, true);
                    } else if ("false".equalsIgnoreCase(str)) {
                        ed.putBoolean(key, false);
                    } else {
                        ed.putString(key, str);
                    }
                }
            }
            ed.commit();

            // Re-apply theme/language and refresh everything
            SettingsScreen.applyTheme(mPrefs.getString(SettingsScreen.PREF_THEME, "dark"));
            notifySettingsChanged();
            updateMasterSwitches(ModuleStatus.isCoreActive(this) || ModuleStatus.isCoreInstalled(this));
            Toast.makeText(this, Localization.get("backup_import_ok"), Toast.LENGTH_SHORT).show();
            recreate();
        } catch (Throwable t) {
            Toast.makeText(this, Localization.get("backup_import_fail") + " " + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_IMAGE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            if (mImageCallback != null) {
                mImageCallback.onImage(data.getData());
            }
        } else if (requestCode == REQ_PICK_FONT && resultCode == RESULT_OK && data != null && data.getData() != null) {
            if (mFontCallback != null) {
                mFontCallback.onFont(data.getData());
            }
        } else if (requestCode == REQ_PICK_THEME && resultCode == RESULT_OK && data != null && data.getData() != null) {
            if (mThemeCallback != null) {
                mThemeCallback.onTheme(data.getData());
            }
        } else if (requestCode == REQ_EXPORT_SETTINGS && resultCode == RESULT_OK && data != null && data.getData() != null) {
            writeSettingsTo(data.getData());
        } else if (requestCode == REQ_IMPORT_SETTINGS && resultCode == RESULT_OK && data != null && data.getData() != null) {
            readSettingsFrom(data.getData());
        }
    }

    private void notifySettingsChanged() {
        try {
            Context deCtx = isDeviceProtectedStorage() ? this : createDeviceProtectedStorageContext();
            if (deCtx != null && mPrefs != null) {
                SharedPreferences dePrefs = deCtx.getSharedPreferences(ConfigConstants.PREFS_NAME, MODE_PRIVATE);
                SharedPreferences.Editor deEditor = dePrefs.edit();
                deEditor.clear();
                for (Map.Entry<String, ?> entry : mPrefs.getAll().entrySet()) {
                    Object val = entry.getValue();
                    if (val instanceof Boolean) deEditor.putBoolean(entry.getKey(), (Boolean) val);
                    else if (val instanceof Integer) deEditor.putInt(entry.getKey(), (Integer) val);
                    else if (val instanceof Long) deEditor.putLong(entry.getKey(), (Long) val);
                    else if (val instanceof Float) deEditor.putFloat(entry.getKey(), (Float) val);
                    else if (val instanceof String) deEditor.putString(entry.getKey(), (String) val);
                    else if (val instanceof java.util.Set) {
                        java.util.HashSet<String> set = new java.util.HashSet<>();
                        for (Object o : (java.util.Set<?>) val) set.add(String.valueOf(o));
                        deEditor.putStringSet(entry.getKey(), set);
                    }
                }
                deEditor.commit();
            }
        } catch (Throwable ignored) {}
        try {
            getContentResolver().notifyChange(ConfigConstants.CONTENT_URI, null);
            Intent intent = new Intent(ConfigConstants.ACTION_SETTINGS_CHANGED);
            sendBroadcast(intent);
        } catch (Throwable ignored) {}
    }

    @Override
    public void onBackPressed() {
        if (mCurrentScreen == 3 && DynamicIslandScreen.handleBackPressed(this, mContainerIslandDetail, mPrefs, this::notifySettingsChanged)) {
            return;
        } else if (isDetailScreen()) {
            showScreen(mPreviousNavScreen);
        } else if (mCurrentScreen != 0) {
            showScreen(0);
        } else {
            super.onBackPressed();
        }
    }
}
