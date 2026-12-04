package com.zalexdev.stryker;

import com.zalexdev.stryker.utils.AppPaths;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.AssetManager;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.hardware.usb.UsbConstants;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbManager;
import android.os.Build;
import android.os.Bundle;
import android.os.StrictMode;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.zalexdev.stryker.about.AboutFragment;
import com.zalexdev.stryker.appintro.AppIntroActivity;
import com.zalexdev.stryker.coremanger.CoreManager;
import com.zalexdev.stryker.custom.Device;
import com.zalexdev.stryker.custom.WiFINetwork;
import com.zalexdev.stryker.dashboard.Dashboard;
import com.zalexdev.stryker.arsenal.ArsenalFragment;
import com.zalexdev.stryker.geomac.GeoMac;
import com.zalexdev.stryker.handshakes.HandshakeStorage;
import com.zalexdev.stryker.localnetwork.LocalMain;
import com.zalexdev.stryker.macchanger.MACChangerFragment;
import com.zalexdev.stryker.metasploit.InstallMetasploit;
import com.zalexdev.stryker.metasploit.utils.MetasploitUtils;
import com.zalexdev.stryker.nmap.NmapScanner;
import com.zalexdev.stryker.nuclei.InstallNuclei;
import com.zalexdev.stryker.ota.UpdateManager;
import com.zalexdev.stryker.settings.SettingsNew;
import com.zalexdev.stryker.utils.Core;
import com.zalexdev.stryker.utils.PromoDialogs;
import com.zalexdev.stryker.hid.ui.HidFragment;
import com.zalexdev.stryker.usbarsenal.ui.UsbArsenalFragment;
import com.zalexdev.stryker.vnc.VNCFragment;
import com.zalexdev.stryker.wifi.Wifi;
import com.zalexdev.stryker.wpair.WpairFragment;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Objects;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.ExecutionException;

public class MainActivity extends AppCompatActivity {

    public static final String EXTRA_OPEN_UPDATE = "open_update";

    private static TextView logo;
    private static ImageView menu;
    private static ImageView settings;
    private static android.content.Context appCtx;
    private com.google.android.material.bottomnavigation.BottomNavigationView bottomNav;
    private android.widget.ImageView appBack;
    private static int lastSelectedItemId = 0;
    private Core core;
    private static FragmentManager fragmentManager;
    private TempFragment tempFragment;
    private static final HashMap<Integer, View> drawerRows = new HashMap<>();
    private static volatile boolean rootlessEngine;
    private static volatile boolean vmReady;
    private boolean engineWatchPending;
    private View engineStatusView;
    private DrawerLayout engineStatusDrawer;
    private static final java.util.LinkedHashMap<Integer, DrawerSpec> DRAWER_SPECS = buildDrawerSpecs();
    private static final java.util.Set<Integer> ROOT_ONLY_IDS = new java.util.HashSet<>(java.util.Arrays.asList(
            R.id.hid_item, R.id.usb_arsenal_item, R.id.macchanger_item));
    private static final java.util.Set<Integer> VM_INDEPENDENT_IDS = new java.util.HashSet<>(java.util.Arrays.asList(
            R.id.dasboard_item, R.id.logs_item, R.id.about_item,
            R.id.wpair_item, R.id.geomac_item,
            R.id.wordlists_item));
    private MetasploitUtils metasploitUtils;
    private ArrayList<WiFINetwork> networks;
    private ArrayList<Device> devices = new ArrayList<>();
    private boolean usbState = false;
    private BottomSheetDialog usbDialog;
    private com.zalexdev.stryker.netdetect.UsbDialogRenderer usbRenderer;
    private final Receiver receiver = new Receiver();

    private volatile boolean landed;
    private volatile boolean launchRunning;
    private boolean firstResume = true;

    @SuppressLint({"NonConstantResourceId", "UseCompatLoadingForDrawables", "SetTextI18n", "SdCardPath"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        core = new Core(this);
        com.zalexdev.stryker.logger.LogStore.from(getApplicationContext());
        setContentView(R.layout.activity_main);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            String NOTIFICATION_PERMISSION = Manifest.permission.POST_NOTIFICATIONS;
            if (checkSelfPermission(NOTIFICATION_PERMISSION) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{NOTIFICATION_PERMISSION}, 1337);
            }
        }
        StrictMode.ThreadPolicy policy = new StrictMode.ThreadPolicy.Builder().permitAll().build();
        StrictMode.setThreadPolicy(policy);
        fragmentManager = getSupportFragmentManager();
        fragmentManager.beginTransaction().replace(R.id.flContent, new Initializing()).commit();
        appCtx = getApplicationContext();
        logo = findViewById(R.id.stryker_main_logo);
        appBack = findViewById(R.id.app_back);
        if (appBack != null) appBack.setOnClickListener(v -> onBackPressed());

        new Thread(this::copyAssets).start();
        if (core.getBoolean("clean_after_update")) {
            new Thread(() -> core.deleteFile(AppPaths.FILES + "/Stryker.apk")).start();
            core.remove("clean_after_update");
        }

        runLaunchFlow();

        rootlessEngine = core != null && core.isRootless();

        View content = findViewById(R.id.flContent);
        if (content != null) com.zalexdev.stryker.utils.HudGridDrawable.apply(content);

        bottomNav = findViewById(R.id.bottom_nav);
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_home) {
                if (landed) receiver.changeFragment(R.id.dasboard_item);
                if (logo != null) logo.setText("StrykerOSS");
                updateBackAffordance();
                return true;
            } else if (id == R.id.nav_tools) {
                showTools();
                return true;
            } else if (id == R.id.nav_shell) {
                launchTerminal();
                return false; // action, not a latched destination
            } else if (id == R.id.nav_settings) {
                showSettings();
                return true;
            }
            return false;
        });

        getSupportFragmentManager().addOnBackStackChangedListener(this::updateBackAffordance);

        refreshEngineStatus();

        if (lastSelectedItemId == 0) {
            receiver.changeFragmentQuiet(R.id.dasboard_item);
        }

        boolean openUpdate = getIntent() != null
                && getIntent().getBooleanExtra(EXTRA_OPEN_UPDATE, false);
        UpdateManager.checkAndPrompt(this, openUpdate);
    }

    private void refreshEngineStatus() {
        if (core == null) return;
        final TextView sys = findViewById(R.id.app_sysid);
        if (!com.zalexdev.stryker.engine.EngineType.isChosen(core)) {
            vmReady = false;
            if (sys != null) sys.setText("ARM64 · NO ENGINE");
            return;
        }
        new Thread(() -> {
            boolean rootless = core.isRootless();
            boolean mounted = !rootless && core.isMounted();
            com.zalexdev.stryker.engine.EngineStatus es =
                    com.zalexdev.stryker.engine.EngineStatus.current(core, mounted, rootless);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (sys != null) sys.setText("ARM64 · " + String.valueOf(es.label).toUpperCase());
                vmReady = es.ready;
                if (rootless && !es.ready && !engineWatchPending && sys != null) {
                    engineWatchPending = true;
                    sys.postDelayed(() -> {
                        engineWatchPending = false;
                        refreshEngineStatus();
                    }, 3000);
                }
            });
        }, "engine-status").start();
    }

    private void wireDrawerRows(View navView, DrawerLayout drawer) {
        drawerRows.clear();
        boolean rootless = core != null && core.isRootless();
        rootlessEngine = rootless;

        View rootNote = navView.findViewById(R.id.root_section_note);
        if (rootNote != null) rootNote.setVisibility(rootless ? View.VISIBLE : View.GONE);

        for (java.util.Map.Entry<Integer, DrawerSpec> e : DRAWER_SPECS.entrySet()) {
            int rowId = e.getKey();
            DrawerSpec spec = e.getValue();
            View row = navView.findViewById(rowId);
            if (row == null) continue;
            TextView title = row.findViewById(R.id.row_title);
            ImageView icon = row.findViewById(R.id.row_icon);
            TextView badge = row.findViewById(R.id.row_badge);
            if (title != null) title.setText(spec.title);
            if (icon != null) {
                icon.setImageResource(spec.iconRes);
                icon.setColorFilter(ContextCompat.getColor(this, R.color.grey));
            }
            drawerRows.put(rowId, row);

            boolean rootOnly = ROOT_ONLY_IDS.contains(rowId);
            boolean needsVm = rootless && !vmReady && !VM_INDEPENDENT_IDS.contains(rowId);
            boolean locked = rootless && (rootOnly || needsVm);

            if (badge != null && rootOnly) {
                badge.setText("ROOT");
                badge.setTextColor(ContextCompat.getColor(this,
                        locked ? R.color.grey : R.color.red));
                badge.setVisibility(View.VISIBLE);
            }

            if (locked) {
                final String why = rootOnly
                        ? spec.title + " needs root hardware — unavailable on the rootless VM"
                        : spec.title + " needs the VM — start it from the dashboard first";
                row.setAlpha(0.45f);
                row.setOnClickListener(v -> android.widget.Toast.makeText(this, why,
                        android.widget.Toast.LENGTH_SHORT).show());
            } else {
                row.setAlpha(1f);
                row.setOnClickListener(v -> {
                    if (drawer.isDrawerOpen(GravityCompat.START)) drawer.closeDrawers();
                    settings.setImageDrawable(ContextCompat.getDrawable(getApplicationContext(), R.drawable.settings));
                    receiver.changeFragment(rowId);
                });
            }
        }
        if (lastSelectedItemId != 0) receiver.changeFragmentQuiet(lastSelectedItemId);
    }

    public MetasploitUtils getMetasploitUtils() {
        return metasploitUtils;
    }

    public void setMetasploitUtils(MetasploitUtils metasploitUtils) {
        this.metasploitUtils = metasploitUtils;
    }

    public ArrayList<Device> getDevices() {
        return devices;
    }

    public void setDevices(ArrayList<Device> devices) {
        this.devices = devices;
    }

    public ArrayList<WiFINetwork> getNetworks() {
        return networks;
    }

    public void setNetworks(ArrayList<WiFINetwork> networks) {
        this.networks = networks;
    }

    private com.zalexdev.stryker.netdetect.UsbFlow usbFlow;

    private void usbDialog() {
        if (usbDialog != null && usbDialog.isShowing()) {
            startUsbFlow();
            return;
        }
        usbDialog = new BottomSheetDialog(this, R.style.ThemeOverlay_Stryker_BottomSheetDialog);
        usbDialog.setDismissWithAnimation(true);
        usbDialog.setContentView(R.layout.usb_dialog);

        com.zalexdev.stryker.netdetect.UsbDialogRenderer renderer =
                new com.zalexdev.stryker.netdetect.UsbDialogRenderer(
                        usbDialog.getWindow() == null
                                ? usbDialog.findViewById(android.R.id.content)
                                : usbDialog.getWindow().getDecorView(),
                        this::applyUsbFix);
        usbRenderer = renderer;
        renderer.renderEmpty();

        View refresh = usbDialog.findViewById(R.id.usb_refresh_btn);
        if (refresh != null) refresh.setOnClickListener(v -> startUsbFlow());

        usbDialog.setOnDismissListener(d -> {
            if (usbFlow != null) usbFlow.cancel();
            usbFlow = null;
            usbRenderer = null;
        });
        usbDialog.show();
        startUsbFlow();
    }

    private void startUsbFlow() {
        if (usbFlow != null) usbFlow.cancel();
        final com.zalexdev.stryker.netdetect.UsbDialogRenderer renderer = usbRenderer;
        if (renderer == null) return;
        usbFlow = new com.zalexdev.stryker.netdetect.UsbFlow(this, (report, chain) ->
                runOnUiThread(() -> {
                    if (usbDialog == null || !usbDialog.isShowing() || usbRenderer != renderer) {
                        return;
                    }
                    renderer.render(report, chain);
                }));
        usbFlow.start();
    }

    private void applyUsbFix(com.zalexdev.stryker.netdetect.UsbChain.Fix fix,
                             com.zalexdev.stryker.netdetect.UsbDeviceReport report) {
        switch (fix) {
            case SETUP_GUEST:
                if (usbDialog != null) usbDialog.dismiss();
                com.zalexdev.stryker.wifi.guest.WifiGuestSetupDialog.show(this, (armed, iface) -> {});
                break;

            case SEARCH_DRIVER:
                openUrl(com.zalexdev.stryker.netdetect.UsbChain.searchUrl(report));
                break;

            case RETRY:
                startUsbFlow();
                break;

            default:
                break;
        }
    }

    private void openUrl(String url) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception ignored) {
        }
    }

    private boolean isConnected() {
        UsbManager manager = (UsbManager) getSystemService(Context.USB_SERVICE);
        if (manager == null) return false;
        for (UsbDevice d : manager.getDeviceList().values()) {
            if (d.getDeviceClass() != UsbConstants.USB_CLASS_HUB) return true;
        }
        return false;
    }

    public void openUsbSheet() {
        runOnUiThread(this::usbDialog);
    }

    private void schedulePromo() {
        new android.os.Handler(getMainLooper()).postDelayed(
                () -> PromoDialogs.maybeShow(MainActivity.this), 1500);
    }

    private void startRootlessLaunch() {
        com.zalexdev.stryker.engine.GuestEngine engine =
                com.zalexdev.stryker.engine.Engines.active(core);
        boolean forced = core.getBoolean(
                com.zalexdev.stryker.engine.EngineType.PREF_FORCED);
        if (!core.getBoolean("first_open")) {
            core.putString("username", "User");
            launchRunning = false;
            startActivity(new Intent(this, AppIntroActivity.class));
            return;
        }
        com.zalexdev.stryker.engine.EngineType chosen =
                com.zalexdev.stryker.engine.EngineType.active(core);
        if (!forced && com.zalexdev.stryker.engine.EnginePayload.outdated(core)) {
            launchRunning = false;
            startActivity(AppIntroActivity.replaceIntent(this, chosen));
            return;
        }
        if (!engine.isInstalled()) {
            launchRunning = false;
            startActivity(AppIntroActivity.updateIntent(this, chosen));
            return;
        }
        if (!isEngineVerified(engine) && !forced) {
            core.putString("username", "User");
            launchRunning = false;
            startActivity(new Intent(this, AppIntroActivity.class));
            return;
        }
        com.zalexdev.stryker.engine.RootlessService.start(this);
        landOn(new Dashboard());
        schedulePromo();
        checkForUsb();
        if (!isConnected()) {
            new Thread(() -> core.getInterfacesList()).start();
        }
        if (!forced) watchEngineBoot(engine);
    }

    private boolean isEngineVerified(com.zalexdev.stryker.engine.GuestEngine engine) {
        String key = com.zalexdev.stryker.engine.EngineType.PREF_VERIFIED;
        if (core.contains(key)) return core.getBoolean(key);
        if (engine.isInstalled() && core.getBoolean("first_open")) {
            core.putBoolean(key, true);
            return true;
        }
        return false;
    }

    private static final long LAUNCH_BOOT_DEADLINE_MS = 210_000;

    private void watchEngineBoot(com.zalexdev.stryker.engine.GuestEngine engine) {
        Thread watchdog = new Thread(() -> {
            long deadline = System.currentTimeMillis() + LAUNCH_BOOT_DEADLINE_MS;
            while (System.currentTimeMillis() < deadline) {
                if (isFinishing() || isDestroyed()) return;
                if (engine.isReady()) return;
                try {
                    Thread.sleep(2000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
            runOnUiThread(() -> showEngineGate(engine));
        }, "engine-watchdog");
        watchdog.setDaemon(true);
        watchdog.start();
    }

    private void showEngineGate(com.zalexdev.stryker.engine.GuestEngine dead) {
        if (isFinishing() || isDestroyed()) return;
        com.zalexdev.stryker.engine.EngineType failed = dead.type();
        com.zalexdev.stryker.engine.EngineType next =
                failed == com.zalexdev.stryker.engine.EngineType.UML
                        ? com.zalexdev.stryker.engine.EngineType.ROOTLESS
                        : com.zalexdev.stryker.engine.EngineType.UML;
        boolean haveAlternative =
                com.zalexdev.stryker.engine.EngineType.rootlessSupported(this)
                        && failed != com.zalexdev.stryker.engine.EngineType.CHROOT;

        androidx.appcompat.app.AlertDialog.Builder b =
                new androidx.appcompat.app.AlertDialog.Builder(this)
                        .setCancelable(false)
                        .setTitle(R.string.setup_gate_title);

        if (haveAlternative) {
            String nextName = com.zalexdev.stryker.engine.Engines.active(this, next).displayName();
            b.setMessage(getString(R.string.setup_gate_body, dead.displayName(), nextName))
                    .setPositiveButton(R.string.setup_gate_action,
                            (d, w) -> reinstallOn(next));
        } else {
            b.setMessage(R.string.setup_gate_dead_body)
                    .setPositiveButton(R.string.setup_gate_retry, (d, w) -> reinstallOn(failed))
                    .setNegativeButton(R.string.setup_gate_quit, (d, w) -> finishAffinity());
        }
        b.show();
    }

    private void reinstallOn(com.zalexdev.stryker.engine.EngineType next) {
        Context appContext = getApplicationContext();
        Thread stop = new Thread(() -> com.zalexdev.stryker.engine.Engines.stopAll(appContext));
        stop.setDaemon(true);
        stop.start();
        com.zalexdev.stryker.engine.EngineType.persist(core, next);
        core.putBoolean(com.zalexdev.stryker.engine.EngineType.PREF_VERIFIED, false);
        Intent intent = new Intent(this, AppIntroActivity.class);
        intent.putExtra(AppIntroActivity.EXTRA_REPAIR_ENGINE, next.name());
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void runLaunchFlow() {
        if (core == null || landed || launchRunning) return;
        launchRunning = true;
        if (core.isRootless()) {
            startRootlessLaunch();
            return;
        }
        if (!core.getBoolean("first_open")) {
            core.putString("username", "User");
            launchRunning = false;
            startActivity(new Intent(this, AppIntroActivity.class));
            return;
        }
        new Thread(() -> {
            if (core.probeFile(Core.CHROOT_MARKER) == Core.Presence.NO
                    || core.probeFolder(Core.CHROOT_ROOT + "/usr") == Core.Presence.NO) {
                launchRunning = false;
                Intent update = AppIntroActivity.updateIntent(this,
                        com.zalexdev.stryker.engine.EngineType.CHROOT);
                if (core.hasLegacyChroot()) {
                    update.putExtra(AppIntroActivity.EXTRA_MIGRATE, true);
                }
                startActivity(update);
                return;
            }
            boolean mounted = core.isMounted() || core.mountCore();
            if (!mounted) {
                landOn(new Error());
                return;
            }
            landOn(new Dashboard());
            runOnUiThread(() -> {
                schedulePromo();
                checkForUsb();
            });
            if (!isConnected()) {
                new Thread(() -> core.getInterfacesList()).start();
            }
            new Thread(() -> {
                if (core != null && core.getBoolean("msf")) {
                    metasploitUtils = new MetasploitUtils(MainActivity.this, MainActivity.this);
                }
                if (core != null) core.chmodFolder(AppPaths.FILES);
            }).start();
        }).start();
    }

    private void landOn(Fragment fragment) {
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            landed = true;
            launchRunning = false;
            fragmentManager.beginTransaction().replace(R.id.flContent, fragment).commitAllowingStateLoss();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshEngineStatus();
        if (firstResume) {
            firstResume = false;
            return;
        }
        runLaunchFlow();
    }

    @SuppressLint("SdCardPath")
    private void copyAssets() {
        AssetManager assetManager = getAssets();
        String[] files = null;
        try {
            files = assetManager.list("");
        } catch (IOException e) {
        }
        if (files != null) for (String filename : files) {
            if (filename.equals(Core.BUSYBOX_ASSET)) continue;
            if (filename.equals("rootless")) continue;
            InputStream in = null;
            OutputStream out = null;
            try {
                in = assetManager.open(filename);
                File outFile = new File(AppPaths.FILES + "/", filename);
                out = new FileOutputStream(outFile);
                copyFile(in, out);
                out.close();
                out = null;
                AppPaths.fixExtractedScript(outFile);
                outFile.setExecutable(true, false);
            } catch (IOException ignored) {
            } finally {
                if (in != null) {
                    try {
                        in.close();
                    } catch (IOException ignored) {
                    }
                }
                if (out != null) {
                    try {
                        out.close();
                    } catch (IOException ignored) {
                    }
                }
            }
        }
        Core.extractBusybox(this);
    }

    private void copyFile(InputStream in, OutputStream out) throws IOException {
        byte[] buffer = new byte[1024];
        int read;
        while ((read = in.read(buffer)) != -1) {
            out.write(buffer, 0, read);
        }
    }

    private void checkForUsb() {
        Timer usb = new Timer();
        usb.scheduleAtFixedRate(new TimerTask() {
            @Override
            public void run() {
                boolean temp = usbState;
                usbState = isConnected();
                if (temp != usbState && usbState) {
                    runOnUiThread(() -> usbDialog());
                } else if (temp != usbState) {
                    runOnUiThread(() -> {
                        if (usbDialog != null) {
                            usbDialog.dismiss();
                        }
                    });
                }
            }
        }, 0, 300);
    }

    private void showTools() {
        getSupportFragmentManager().beginTransaction()
                .setCustomAnimations(R.anim.nav_fade_enter, R.anim.nav_fade_exit)
                .replace(R.id.flContent, new com.zalexdev.stryker.tools.ToolsFragment())
                .commit();
        if (logo != null) logo.setText("TOOLS");
        updateBackAffordance();
    }

    private void launchTerminal() {
        Intent terminal = new Intent(this, com.stryker.terminal.ui.term.NeoTermActivity.class);
        terminal.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        terminal.putExtra(com.stryker.terminal.ui.term.NeoTermActivity.EXTRA_NEW_SESSION, true);
        startActivity(terminal);
    }

    private void showSettings() {
        tempFragment = new TempFragment(getSupportFragmentManager().findFragmentById(R.id.flContent),
                lastSelectedItemId != 0 ? lastSelectedItemId : R.id.dasboard_item);
        getSupportFragmentManager().beginTransaction()
                .setCustomAnimations(R.anim.settings_open_enter, R.anim.settings_open_exit)
                .replace(R.id.flContent, new SettingsNew())
                .commit();
        if (logo != null) logo.setText("SETTINGS");
        updateBackAffordance();
    }

    private void goHome() {
        receiver.changeFragment(R.id.dasboard_item);
        if (bottomNav != null) bottomNav.setSelectedItemId(R.id.nav_home);
        if (logo != null) logo.setText("StrykerOSS");
        updateBackAffordance();
    }

    private void updateBackAffordance() {
        if (appBack == null) return;
        Fragment cur = getSupportFragmentManager().findFragmentById(R.id.flContent);
        boolean deep = getSupportFragmentManager().getBackStackEntryCount() > 0
                || cur instanceof SettingsNew;
        appBack.setVisibility(deep ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onBackPressed() {
        FragmentManager fm = getSupportFragmentManager();
        Fragment current = fm.findFragmentById(R.id.flContent);
        if (current instanceof SettingsNew) {
            if (((SettingsNew) current).popChild()) return;
            goHome();
            return;
        }
        if (fm.getBackStackEntryCount() > 0) {
            fm.popBackStack();
            return;
        }
        if (!(current instanceof Dashboard)) {
            goHome();
            return;
        }
        super.onBackPressed();
    }

    private static class TempFragment {

        private final Fragment fragment;
        private final int itemId;

        public TempFragment(Fragment fragment, int itemId) {
            this.fragment = fragment;
            this.itemId = itemId;
        }

        public Fragment getFragment() {
            return fragment;
        }

        public int getItemId() {
            return itemId;
        }
    }

    private interface MainActivityReceiver {
        void setTitle(String title);
        void restoreTitle();
        String getTitle();
        void setToolBarMenuEnabled(boolean bool);
        boolean isToolBarMenuEnabled();
        void changeFragmentQuiet(int itemId);
        void changeFragment(int itemId);
        void changeFragment(int motherItemId, Fragment fragment);
        void changeFragment(int motherItemId, Fragment fragment, String backstackName);
    }

    public static class Receiver implements MainActivityReceiver {

        @Override
        public void setTitle(String title) {
            logo.setText(title);
        }

        @SuppressLint("SetTextI18n")
        @Override
        public void restoreTitle() {
            logo.setText("StrykerOSS");
        }

        @Override
        public String getTitle() {
            return logo.getText().toString();
        }

        @Override
        public void setToolBarMenuEnabled(boolean bool) {
            if (menu != null) {
                menu.setEnabled(bool);
                menu.setAlpha(bool ? 1f : .75f);
            }
            if (settings != null) {
                settings.setEnabled(bool);
                settings.setAlpha(bool ? 1f : .75f);
            }
        }

        @Override
        public boolean isToolBarMenuEnabled() {
            return (menu == null || menu.isEnabled()) && (settings == null || settings.isEnabled());
        }

        @Override
        public void changeFragmentQuiet(int itemId) {
            View prev = drawerRows.get(lastSelectedItemId);
            if (prev != null) styleDrawerRow(prev, false, lastSelectedItemId);
            View next = drawerRows.get(itemId);
            if (next != null) styleDrawerRow(next, true, itemId);
            lastSelectedItemId = itemId;
        }

        private void styleDrawerRow(View row, boolean active, int itemId) {
            row.setActivated(active);
            Context ctx = row.getContext();
            TextView title = row.findViewById(R.id.row_title);
            ImageView icon = row.findViewById(R.id.row_icon);
            DrawerSpec spec = DRAWER_SPECS.get(itemId);
            if (active) {
                if (title != null) {
                    title.setTextColor(ContextCompat.getColor(ctx, R.color.stryker_accent));
                    title.setTypeface(null, android.graphics.Typeface.BOLD);
                }
                if (icon != null && spec != null) {
                    icon.setColorFilter(spec.activeTint);
                }
            } else {
                if (title != null) {
                    title.setTextColor(ContextCompat.getColor(ctx, R.color.night_contrast));
                    title.setTypeface(null, android.graphics.Typeface.NORMAL);
                }
                if (icon != null) {
                    icon.setColorFilter(ContextCompat.getColor(ctx, R.color.grey));
                }
            }
        }

        @Override
        public void changeFragment(int itemId) {
            changeFragment(itemId, R.anim.nav_fade_enter, R.anim.nav_fade_exit);
        }

        public void changeFragment(int itemId, int enterAnim, int exitAnim) {
            if (rootlessEngine && appCtx != null) {
                DrawerSpec spec = DRAWER_SPECS.get(itemId);
                String name = spec == null ? "This tool" : spec.title;
                if (ROOT_ONLY_IDS.contains(itemId)) {
                    android.widget.Toast.makeText(appCtx,
                            name + " needs root hardware — unavailable on the rootless VM",
                            android.widget.Toast.LENGTH_SHORT).show();
                    return;
                }
                if (!vmReady && !VM_INDEPENDENT_IDS.contains(itemId)) {
                    android.widget.Toast.makeText(appCtx,
                            name + " needs the VM — start it from the dashboard first",
                            android.widget.Toast.LENGTH_SHORT).show();
                    return;
                }
            }
            changeFragmentQuiet(itemId);
            if (itemId == R.id.terminal_item) {
                Intent terminal = new Intent(appCtx,
                        com.stryker.terminal.ui.term.NeoTermActivity.class);
                terminal.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                terminal.putExtra(com.stryker.terminal.ui.term.NeoTermActivity.EXTRA_NEW_SESSION, true);
                appCtx.startActivity(terminal);
                return;
            }
            Fragment target = fragmentFor(itemId);
            if (target != null) {
                if (fragmentManager.getBackStackEntryCount() > 0) {
                    fragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
                }
                fragmentManager.beginTransaction()
                        .setCustomAnimations(enterAnim, exitAnim)
                        .replace(R.id.flContent, target)
                        .commit();
            }
        }

        static Fragment fragmentFor(int itemId) {
            if (itemId == R.id.wifi_item) return new Wifi();
            if (itemId == R.id.lan_item) return new LocalMain();
            if (itemId == R.id.macchanger_item) return new MACChangerFragment();
            if (itemId == R.id.dasboard_item) return new Dashboard();
            if (itemId == R.id.arsenal_item) return new ArsenalFragment();
            if (itemId == R.id.manager_item) return new CoreManager();
            if (itemId == R.id.nuclei_item) return new InstallNuclei();
            if (itemId == R.id.hs_item) return new HandshakeStorage();
            if (itemId == R.id.metasploit_item) return new InstallMetasploit();
            if (itemId == R.id.wordlists_item) return new com.zalexdev.stryker.wordlists.WordlistsFragment();
            if (itemId == R.id.geomac_item) return new GeoMac();
            if (itemId == R.id.nmap_item) return new NmapScanner();
            if (itemId == R.id.wpair_item) return new WpairFragment();
            if (itemId == R.id.about_item) return new AboutFragment();
            if (itemId == R.id.logs_item) return new com.zalexdev.stryker.logger.LoggerFragment();
            if (itemId == R.id.vnc_item) return new VNCFragment();
            if (itemId == R.id.hid_item) return new HidFragment();
            if (itemId == R.id.usb_arsenal_item) return new UsbArsenalFragment();
            return null;
        }

        @Override
        public void changeFragment(int motherItemId, Fragment fragment) {
            changeFragment(motherItemId, fragment, null);
        }

        @Override
        public void changeFragment(int motherItemId, Fragment fragment, String backstackName) {
            changeFragmentQuiet(motherItemId);
            FragmentTransaction transaction = fragmentManager.beginTransaction()
                    .setCustomAnimations(R.anim.nav_fade_enter, R.anim.nav_fade_exit,
                            R.anim.nav_fade_enter, R.anim.nav_fade_exit)
                    .replace(R.id.flContent, fragment);
            if (backstackName != null && !backstackName.isEmpty()) {
                transaction.addToBackStack(backstackName);
            }
            transaction.commit();
        }
    }

    // Operator redesign: tool categories (order defines the Tools-screen grouping).
    static final String CAT_ESSENTIALS = "ESSENTIALS";
    static final String CAT_WIRELESS   = "WIRELESS";
    static final String CAT_NETWORK    = "NETWORK";
    static final String CAT_OFFENSIVE  = "OFFENSIVE";
    static final String CAT_TOOLS      = "TOOLS";
    static final String CAT_ROOT       = "ROOT";
    static final java.util.List<String> CATEGORY_ORDER = java.util.Arrays.asList(
            CAT_ESSENTIALS, CAT_WIRELESS, CAT_NETWORK, CAT_OFFENSIVE, CAT_TOOLS, CAT_ROOT);

    private static final class DrawerSpec {
        final String title;
        final int iconRes;
        final int activeTint;
        final String category;

        DrawerSpec(String title, int iconRes, int activeTint, String category) {
            this.title = title;
            this.iconRes = iconRes;
            this.activeTint = activeTint;
            this.category = category;
        }
    }

    /** Row ids in registry order that belong to the given category. */
    public static java.util.List<Integer> toolIdsForCategory(String category) {
        java.util.List<Integer> ids = new java.util.ArrayList<>();
        for (java.util.Map.Entry<Integer, DrawerSpec> e : DRAWER_SPECS.entrySet()) {
            if (category.equals(e.getValue().category)) ids.add(e.getKey());
        }
        return ids;
    }

    // ---- Public registry accessors for the Tools screen (Task 6) ----
    public static java.util.List<String> categoryOrder() { return CATEGORY_ORDER; }
    public static String toolTitle(int rowId) {
        DrawerSpec s = DRAWER_SPECS.get(rowId); return s == null ? "" : s.title;
    }
    public static int toolIcon(int rowId) {
        DrawerSpec s = DRAWER_SPECS.get(rowId); return s == null ? 0 : s.iconRes;
    }
    public static boolean toolRootOnly(int rowId) { return ROOT_ONLY_IDS.contains(rowId); }

    /** Open a tool from the Tools screen, applying the same gating as the drawer did,
     *  and adding a back-stack entry so Back returns to the Tools list. */
    public void openTool(int rowId) {
        if (rootlessEngine) {
            String name = toolTitle(rowId);
            if (ROOT_ONLY_IDS.contains(rowId)) {
                android.widget.Toast.makeText(this,
                        name + " needs root hardware — unavailable on the rootless VM",
                        android.widget.Toast.LENGTH_SHORT).show();
                return;
            }
            if (!vmReady && !VM_INDEPENDENT_IDS.contains(rowId)) {
                android.widget.Toast.makeText(this,
                        name + " needs the VM — start it from the dashboard first",
                        android.widget.Toast.LENGTH_SHORT).show();
                return;
            }
        }
        if (rowId == R.id.terminal_item) { launchTerminal(); return; }
        Fragment target = Receiver.fragmentFor(rowId);
        if (target == null) return;
        receiver.changeFragmentQuiet(rowId);
        getSupportFragmentManager().beginTransaction()
                .setCustomAnimations(R.anim.nav_fade_enter, R.anim.nav_fade_exit,
                        R.anim.nav_fade_enter, R.anim.nav_fade_exit)
                .replace(R.id.flContent, target)
                .addToBackStack("tool")
                .commit();
        if (logo != null) logo.setText(toolTitle(rowId));
    }

    private static java.util.LinkedHashMap<Integer, DrawerSpec> buildDrawerSpecs() {
        java.util.LinkedHashMap<Integer, DrawerSpec> m = new java.util.LinkedHashMap<>();
        m.put(R.id.dasboard_item,     new DrawerSpec("Dashboard",        R.drawable.home,        0xFF1565C0, CAT_ESSENTIALS));
        m.put(R.id.terminal_item,     new DrawerSpec("Terminal",         R.drawable.terminal,    0xFF1565C0, CAT_ESSENTIALS));
        m.put(R.id.logs_item,         new DrawerSpec("Logs",             R.drawable.bug_report,  0xFF1565C0, CAT_ESSENTIALS));
        m.put(R.id.wifi_item,         new DrawerSpec("WiFi networks",    R.drawable.wifi,        0xFF1565C0, CAT_WIRELESS));
        m.put(R.id.hs_item,           new DrawerSpec("Handshakes",       R.drawable.storage,     0xFF00897B, CAT_WIRELESS));
        m.put(R.id.macchanger_item,   new DrawerSpec("MAC changer",      R.drawable.password,    0xFF1565C0, CAT_ROOT));
        m.put(R.id.wpair_item,        new DrawerSpec("WhisperPair (BLE)", R.drawable.wpair,      0xFF3949AB, CAT_WIRELESS));
        m.put(R.id.lan_item,          new DrawerSpec("Local network",    R.drawable.lan,         0xFFAB47BC, CAT_NETWORK));
        m.put(R.id.nmap_item,         new DrawerSpec("Nmap",             R.drawable.scanner,     0xFFAB47BC, CAT_NETWORK));
        m.put(R.id.nuclei_item,       new DrawerSpec("Web scanner",      R.drawable.webscan,     0xFF3949AB, CAT_OFFENSIVE));
        m.put(R.id.arsenal_item,      new DrawerSpec("Arsenal",          R.drawable.motion_blur, 0xFFEF6C00, CAT_OFFENSIVE));
        m.put(R.id.hid_item,          new DrawerSpec("HID Attacks",      R.drawable.keyboard,    0xFFC62828, CAT_ROOT));
        m.put(R.id.metasploit_item,   new DrawerSpec("Metasploit",       R.drawable.shield,      0xFFC62828, CAT_OFFENSIVE));
        m.put(R.id.wordlists_item,    new DrawerSpec("Wordlists",        R.drawable.summarize,   0xFF5E35B1, CAT_TOOLS));
        m.put(R.id.geomac_item,       new DrawerSpec("GeoMac",           R.drawable.map,         0xFF00838F, CAT_TOOLS));
        m.put(R.id.vnc_item,          new DrawerSpec("VNC desktop",      R.drawable.vnc,         0xFF5E35B1, CAT_TOOLS));
        m.put(R.id.usb_arsenal_item,  new DrawerSpec("USB Arsenal",      R.drawable.usb,         0xFF1565C0, CAT_ROOT));
        m.put(R.id.manager_item,      new DrawerSpec("Core manager",     R.drawable.tune,        0xFF5E35B1, CAT_TOOLS));
        m.put(R.id.about_item,        new DrawerSpec("About",            R.drawable.info_outlined, 0xFF1565C0, CAT_TOOLS));
        int uncategorized = 0;
        for (DrawerSpec s : m.values()) if (s.category == null) uncategorized++;
        android.util.Log.i("Stryker", "tool registry: " + m.size() + " specs, "
                + uncategorized + " uncategorized");
        return m;
    }
}
