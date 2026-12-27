package id.resilien.romcleaner;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * RomCleaner read-only scanner prototype.
 *
 * This activity can request storage access, scan metadata, display results,
 * and share a text report. It contains no file deletion or modification flow.
 */
public final class MainActivity extends Activity {
    private static final String PREFS = "romcleaner";
    private static final String PREF_DARK = "dark_theme";
    private static final int REQUEST_READ_STORAGE = 1001;
    private static final int DETAIL_LIMIT = 200;

    private Scanner.Result scanResult;
    private boolean scanning;
    private String detailCategory;
    private Scanner.Direction detailDirection = Scanner.Direction.RECEIVED;

    private int colorBackground;
    private int colorSurface;
    private int colorMutedSurface;
    private int colorText;
    private int colorMuted;
    private int colorBorder;
    private int colorAccent;
    private int colorAccentSoft;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyThemeColors();
        showDashboard();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (detailCategory == null && !scanning) {
            showDashboard();
        }
    }

    @Override
    public void onBackPressed() {
        if (detailCategory != null) {
            detailCategory = null;
            showDashboard();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            String[] permissions,
            int[] grantResults
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_READ_STORAGE) {
            showDashboard();
        }
    }

    private void showDashboard() {
        detailCategory = null;
        LinearLayout root = pageRoot();
        root.addView(header());

        root.addView(storageHero());

        if (!hasStorageAccess()) {
            root.addView(permissionCard());
        } else {
            root.addView(scanCard());
        }

        if (scanResult != null) {
            root.addView(sectionTitle("WhatsApp Cleaner", "Read-only results"));
            root.addView(whatsAppSummaryCard());
            root.addView(categoryList());

            root.addView(sectionTitle("Largest folders", "Shared storage"));
            root.addView(folderList());
        } else if (hasStorageAccess()) {
            root.addView(emptyStateCard());
        }

        root.addView(sectionTitle("System tools", "Later phases"));
        root.addView(toolsCard());
        root.addView(safetyCard());

        TextView footer = text(
                "RomCleaner 0.1.0 · Read-only scanner · by resilien.id",
                11,
                colorMuted,
                Typeface.NORMAL
        );
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, dp(20), 0, dp(8));
        root.addView(footer);

        setContentView(scroll(root));
    }

    private void showDetail(String category, Scanner.Direction direction) {
        detailCategory = category;
        detailDirection = direction;

        LinearLayout root = pageRoot();
        Button back = smallButton("← Dashboard", false);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                showDashboard();
            }
        });
        root.addView(back, wrapContent());

        TextView title = text(category, 31, colorText, Typeface.BOLD);
        title.setPadding(0, dp(16), 0, dp(4));
        root.addView(title);

        Scanner.CategorySummary summary = scanResult.categories.get(category);
        long count = summary.countByDirection.get(direction);
        long size = summary.sizeByDirection.get(direction);
        TextView subtitle = text(
                direction.label + " · " + formatCount(count) + " files · " + formatBytes(size)
                        + "\nSorted by largest first. This prototype cannot delete files.",
                13,
                colorMuted,
                Typeface.NORMAL
        );
        subtitle.setLineSpacing(0, 1.25f);
        root.addView(subtitle);

        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setPadding(dp(4), dp(4), dp(4), dp(4));
        tabs.setBackground(rounded(colorMutedSurface, 16, colorBorder));
        LinearLayout.LayoutParams tabsParams = matchWrap();
        tabsParams.topMargin = dp(16);
        root.addView(tabs, tabsParams);

        for (final Scanner.Direction tab : Scanner.Direction.values()) {
            Button button = smallButton(tab.label, tab == direction);
            button.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    showDetail(category, tab);
                }
            });
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    0,
                    dp(42),
                    1f
            );
            params.setMargins(dp(2), 0, dp(2), 0);
            tabs.addView(button, params);
        }

        List<Scanner.MediaFile> files = new ArrayList<>();
        for (Scanner.MediaFile file : scanResult.whatsAppFiles) {
            if (file.category.equals(category) && file.direction == direction) {
                files.add(file);
                if (files.size() >= DETAIL_LIMIT) break;
            }
        }

        root.addView(sectionTitle(
                "Largest files",
                files.size() == DETAIL_LIMIT ? "Top " + DETAIL_LIMIT : formatCount(files.size()) + " shown"
        ));

        LinearLayout list = cardContainer();
        if (files.isEmpty()) {
            list.addView(rowText("No files found", "Nothing in this category and direction.", ""));
        } else {
            for (int i = 0; i < files.size(); i++) {
                Scanner.MediaFile file = files.get(i);
                list.addView(fileRow(file));
                if (i < files.size() - 1) list.addView(divider());
            }
        }
        root.addView(list);
        setContentView(scroll(root));
    }

    private LinearLayout header() {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, dp(8), 0, dp(18));

        TextView mark = text("R", 22, Color.WHITE, Typeface.BOLD);
        mark.setGravity(Gravity.CENTER);
        mark.setBackground(rounded(colorAccent, 13, colorAccent));
        header.addView(mark, new LinearLayout.LayoutParams(dp(46), dp(46)));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setPadding(dp(12), 0, 0, 0);
        titles.addView(text("RomCleaner", 22, colorText, Typeface.BOLD));
        titles.addView(text("System + WhatsApp cleaner", 12, colorMuted, Typeface.NORMAL));
        header.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button theme = smallButton(isDarkTheme() ? "Light" : "Dark", false);
        theme.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                getSharedPreferences(PREFS, MODE_PRIVATE)
                        .edit()
                        .putBoolean(PREF_DARK, !isDarkTheme())
                        .apply();
                applyThemeColors();
                if (detailCategory == null) {
                    showDashboard();
                } else {
                    showDetail(detailCategory, detailDirection);
                }
            }
        });
        header.addView(theme);
        return header;
    }

    private LinearLayout storageHero() {
        File external = Environment.getExternalStorageDirectory();
        StatFs statFs = new StatFs(external.getAbsolutePath());
        long total = statFs.getTotalBytes();
        long free = statFs.getAvailableBytes();
        long used = Math.max(0L, total - free);
        int percent = total == 0 ? 0 : (int) Math.round(used * 100.0 / total);

        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(dp(20), dp(20), dp(20), dp(20));
        hero.setBackground(rounded(colorAccent, 26, colorAccent));

        hero.addView(text("READ-ONLY SCANNER", 11, Color.rgb(220, 236, 255), Typeface.BOLD));
        TextView headline = text(
                scanResult == null
                        ? "See what is using your storage."
                        : formatBytes(scanResult.whatsAppSizeBytes) + " of WhatsApp media found.",
                30,
                Color.WHITE,
                Typeface.BOLD
        );
        headline.setPadding(0, dp(8), 0, dp(8));
        headline.setLineSpacing(0, 1.05f);
        hero.addView(headline);
        hero.addView(text(
                "Scan and review only. This version cannot delete, move, or rename files.",
                13,
                Color.rgb(230, 241, 255),
                Typeface.NORMAL
        ));

        LinearLayout barOuter = new LinearLayout(this);
        barOuter.setBackground(rounded(Color.argb(70, 255, 255, 255), 99, Color.TRANSPARENT));
        View barInner = new View(this);
        barInner.setBackground(rounded(Color.WHITE, 99, Color.WHITE));
        LinearLayout.LayoutParams innerParams = new LinearLayout.LayoutParams(
                0,
                dp(9),
                Math.max(1, percent)
        );
        barOuter.addView(barInner, innerParams);
        View spacer = new View(this);
        barOuter.addView(spacer, new LinearLayout.LayoutParams(0, dp(9), Math.max(1, 100 - percent)));
        LinearLayout.LayoutParams barParams = matchWrap();
        barParams.topMargin = dp(18);
        hero.addView(barOuter, barParams);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        TextView usedText = text(formatBytes(used) + " used", 12, Color.WHITE, Typeface.NORMAL);
        TextView freeText = text(formatBytes(free) + " free", 12, Color.WHITE, Typeface.NORMAL);
        freeText.setGravity(Gravity.END);
        row.addView(usedText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(freeText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.setPadding(0, dp(8), 0, 0);
        hero.addView(row);
        return hero;
    }

    private LinearLayout permissionCard() {
        LinearLayout card = cardContainer();
        card.setPadding(dp(18), dp(18), dp(18), dp(18));
        card.addView(text("Storage access needed", 18, colorText, Typeface.BOLD));
        TextView body = text(
                "RomCleaner needs All Files Access to read WhatsApp media folders and calculate folder sizes. "
                        + "Version 0.1.0 only reads file names, sizes, dates, and paths.",
                13,
                colorMuted,
                Typeface.NORMAL
        );
        body.setPadding(0, dp(8), 0, dp(16));
        body.setLineSpacing(0, 1.3f);
        card.addView(body);

        Button grant = primaryButton("Grant storage access");
        grant.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                requestStorageAccess();
            }
        });
        card.addView(grant, matchWrap());
        return withTopMargin(card, 14);
    }

    private LinearLayout scanCard() {
        LinearLayout card = cardContainer();
        card.setPadding(dp(18), dp(18), dp(18), dp(18));

        String title = scanning
                ? "Scanning…"
                : scanResult == null ? "Ready to scan" : "Scan complete";
        card.addView(text(title, 18, colorText, Typeface.BOLD));

        String body = scanning
                ? "Reading WhatsApp media and shared-storage folder sizes. Large libraries may take a moment."
                : scanResult == null
                        ? "The first scan reads metadata only and does not change any file."
                        : "Scanned " + formatDateTime(scanResult.scannedAtMillis)
                                + ". Inaccessible folders: " + scanResult.inaccessibleDirectories + ".";
        TextView bodyView = text(body, 13, colorMuted, Typeface.NORMAL);
        bodyView.setPadding(0, dp(8), 0, dp(16));
        bodyView.setLineSpacing(0, 1.3f);
        card.addView(bodyView);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);

        Button scan = primaryButton(scanning ? "Scanning…" : scanResult == null ? "Start scan" : "Scan again");
        scan.setEnabled(!scanning);
        scan.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                startScan();
            }
        });
        actions.addView(scan, new LinearLayout.LayoutParams(0, dp(50), 1f));

        if (scanResult != null && !scanning) {
            Button share = smallButton("Share report", false);
            share.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    shareReport();
                }
            });
            LinearLayout.LayoutParams shareParams = new LinearLayout.LayoutParams(0, dp(50), 1f);
            shareParams.leftMargin = dp(10);
            actions.addView(share, shareParams);
        }
        card.addView(actions);
        return withTopMargin(card, 14);
    }

    private LinearLayout emptyStateCard() {
        LinearLayout card = cardContainer();
        card.setPadding(dp(18), dp(18), dp(18), dp(18));
        card.addView(text("What the scanner checks", 16, colorText, Typeface.BOLD));
        TextView body = text(
                "• WhatsApp and WhatsApp Business media\n"
                        + "• Received, Sent, and Private folders\n"
                        + "• Largest shared-storage folders\n"
                        + "• Chat databases and backups are excluded",
                13,
                colorMuted,
                Typeface.NORMAL
        );
        body.setPadding(0, dp(10), 0, 0);
        body.setLineSpacing(0, 1.35f);
        card.addView(body);
        return withTopMargin(card, 14);
    }

    private LinearLayout whatsAppSummaryCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(18), dp(18), dp(18));
        card.setBackground(rounded(colorAccentSoft, 23, colorBorder));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView icon = text("W", 19, Color.WHITE, Typeface.BOLD);
        icon.setGravity(Gravity.CENTER);
        icon.setBackground(rounded(colorAccent, 15, colorAccent));
        row.addView(icon, new LinearLayout.LayoutParams(dp(48), dp(48)));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setPadding(dp(12), 0, 0, 0);
        titles.addView(text("WhatsApp media", 16, colorText, Typeface.BOLD));
        titles.addView(text(
                scanResult.whatsAppMediaRoots.isEmpty()
                        ? "No WhatsApp media folder found"
                        : scanResult.whatsAppMediaRoots.size() + " media folder(s) found",
                12,
                colorMuted,
                Typeface.NORMAL
        ));
        row.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout total = new LinearLayout(this);
        total.setOrientation(LinearLayout.VERTICAL);
        TextView size = text(formatBytes(scanResult.whatsAppSizeBytes), 23, colorText, Typeface.BOLD);
        size.setGravity(Gravity.END);
        TextView count = text(formatCount(scanResult.whatsAppFileCount) + " files", 11, colorMuted, Typeface.NORMAL);
        count.setGravity(Gravity.END);
        total.addView(size);
        total.addView(count);
        row.addView(total);
        card.addView(row);

        if (!scanResult.whatsAppMediaRoots.isEmpty()) {
            StringBuilder paths = new StringBuilder();
            for (File root : scanResult.whatsAppMediaRoots) {
                if (paths.length() > 0) paths.append('\n');
                paths.append(root.getAbsolutePath());
            }
            TextView pathView = text(paths.toString(), 11, colorMuted, Typeface.NORMAL);
            pathView.setPadding(0, dp(14), 0, 0);
            pathView.setLineSpacing(0, 1.3f);
            card.addView(pathView);
        }
        return card;
    }

    private LinearLayout categoryList() {
        LinearLayout list = cardContainer();
        list.setPadding(0, dp(4), 0, dp(4));
        boolean first = true;
        for (final String category : Scanner.CATEGORY_ORDER) {
            Scanner.CategorySummary summary = scanResult.categories.get(category);
            if (!first) list.addView(divider());
            first = false;

            LinearLayout row = rowText(
                    category,
                    formatCount(summary.fileCount) + " files · Received "
                            + formatBytes(summary.sizeByDirection.get(Scanner.Direction.RECEIVED))
                            + " · Sent " + formatBytes(summary.sizeByDirection.get(Scanner.Direction.SENT))
                            + " · Private " + formatBytes(summary.sizeByDirection.get(Scanner.Direction.PRIVATE)),
                    formatBytes(summary.sizeBytes)
            );
            row.setClickable(true);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    showDetail(category, Scanner.Direction.RECEIVED);
                }
            });
            list.addView(row);
        }
        return withTopMargin(list, 10);
    }

    private LinearLayout folderList() {
        LinearLayout list = cardContainer();
        list.setPadding(0, dp(4), 0, dp(4));
        int limit = Math.min(8, scanResult.topFolders.size());
        if (limit == 0) {
            list.addView(rowText("No folders found", "Shared storage could not be listed.", ""));
        }
        for (int i = 0; i < limit; i++) {
            Scanner.FolderSummary folder = scanResult.topFolders.get(i);
            if (i > 0) list.addView(divider());
            String detail = formatCount(folder.fileCount) + " files";
            if (folder.inaccessibleDirectories > 0) {
                detail += " · " + folder.inaccessibleDirectories + " inaccessible folder(s)";
            }
            detail += "\n" + folder.path;
            list.addView(rowText(folder.name, detail, formatBytes(folder.sizeBytes)));
        }
        return list;
    }

    private LinearLayout toolsCard() {
        LinearLayout list = cardContainer();
        list.setPadding(0, dp(4), 0, dp(4));
        String[][] tools = {
                {"CorpseFinder", "Remnants of uninstalled apps"},
                {"AppCleaner", "App caches"},
                {"SystemCleaner", "Logs, thumbnails, and temporary files"},
                {"Deduplicator", "Identical files found by hash"},
                {"Storage Analyzer", "Folder map and largest files"},
                {"Scheduler", "Off by default in the full app"}
        };
        for (int i = 0; i < tools.length; i++) {
            if (i > 0) list.addView(divider());
            list.addView(rowText(tools[i][0], tools[i][1], "Later"));
        }
        return list;
    }

    private LinearLayout safetyCard() {
        LinearLayout card = cardContainer();
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        card.addView(text("Safe by design", 15, colorText, Typeface.BOLD));
        TextView body = text(
                "No delete button exists in this build. WhatsApp databases and backups are excluded, "
                        + "and the app has no internet or root access.",
                12,
                colorMuted,
                Typeface.NORMAL
        );
        body.setPadding(0, dp(6), 0, 0);
        body.setLineSpacing(0, 1.35f);
        card.addView(body);
        return withTopMargin(card, 14);
    }

    private void startScan() {
        if (scanning) return;
        if (!hasStorageAccess()) {
            requestStorageAccess();
            return;
        }
        scanning = true;
        showDashboard();

        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final Scanner.Result result = Scanner.scan(
                            Environment.getExternalStorageDirectory()
                    );
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            scanResult = result;
                            scanning = false;
                            showDashboard();
                        }
                    });
                } catch (final RuntimeException error) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            scanning = false;
                            showDashboard();
                            Toast.makeText(
                                    MainActivity.this,
                                    "Scan failed: " + error.getMessage(),
                                    Toast.LENGTH_LONG
                            ).show();
                        }
                    });
                }
            }
        }, "romcleaner-scanner").start();
    }

    private boolean hasStorageAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Environment.isExternalStorageManager();
        }
        return checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void requestStorageAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                Intent intent = new Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:" + getPackageName())
                );
                startActivity(intent);
            } catch (RuntimeException error) {
                startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
            }
        } else {
            requestPermissions(
                    new String[]{Manifest.permission.READ_EXTERNAL_STORAGE},
                    REQUEST_READ_STORAGE
            );
        }
    }

    private void shareReport() {
        if (scanResult == null) return;
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_SUBJECT, "RomCleaner scan report");
        intent.putExtra(Intent.EXTRA_TEXT, buildReport());
        startActivity(Intent.createChooser(intent, "Share scan report"));
    }

    private String buildReport() {
        StringBuilder report = new StringBuilder();
        report.append("RomCleaner read-only scan report\n");
        report.append("Scanned: ").append(formatDateTime(scanResult.scannedAtMillis)).append("\n\n");
        report.append("WhatsApp media: ")
                .append(formatBytes(scanResult.whatsAppSizeBytes))
                .append(" · ")
                .append(formatCount(scanResult.whatsAppFileCount))
                .append(" files\n");

        for (String category : Scanner.CATEGORY_ORDER) {
            Scanner.CategorySummary summary = scanResult.categories.get(category);
            if (summary.fileCount == 0) continue;
            report.append("- ").append(category).append(": ")
                    .append(formatBytes(summary.sizeBytes))
                    .append(" · ").append(formatCount(summary.fileCount)).append(" files")
                    .append(" (Received ")
                    .append(formatBytes(summary.sizeByDirection.get(Scanner.Direction.RECEIVED)))
                    .append(", Sent ")
                    .append(formatBytes(summary.sizeByDirection.get(Scanner.Direction.SENT)))
                    .append(", Private ")
                    .append(formatBytes(summary.sizeByDirection.get(Scanner.Direction.PRIVATE)))
                    .append(")\n");
        }

        report.append("\nLargest shared-storage folders:\n");
        int limit = Math.min(8, scanResult.topFolders.size());
        for (int i = 0; i < limit; i++) {
            Scanner.FolderSummary folder = scanResult.topFolders.get(i);
            report.append("- ").append(folder.name).append(": ")
                    .append(formatBytes(folder.sizeBytes))
                    .append(" · ").append(formatCount(folder.fileCount)).append(" files\n");
        }
        report.append("\nInaccessible folders: ")
                .append(scanResult.inaccessibleDirectories)
                .append("\nNo files were deleted or modified.");
        return report.toString();
    }

    private LinearLayout pageRoot() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(18), dp(18), dp(28));
        root.setBackgroundColor(colorBackground);
        return root;
    }

    private ScrollView scroll(LinearLayout root) {
        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.setBackgroundColor(colorBackground);
        scrollView.addView(root, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));
        return scrollView;
    }

    private LinearLayout sectionTitle(String title, String subtitle) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.BOTTOM);
        row.setPadding(dp(2), dp(24), dp(2), dp(10));
        TextView titleView = text(title, 17, colorText, Typeface.BOLD);
        TextView subtitleView = text(subtitle, 12, colorMuted, Typeface.NORMAL);
        subtitleView.setGravity(Gravity.END);
        row.addView(titleView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(subtitleView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private LinearLayout cardContainer() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(rounded(colorSurface, 22, colorBorder));
        return card;
    }

    private LinearLayout rowText(String title, String detail, String value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(14), dp(16), dp(14));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(text(title, 14, colorText, Typeface.BOLD));
        TextView detailView = text(detail, 12, colorMuted, Typeface.NORMAL);
        detailView.setPadding(0, dp(3), 0, 0);
        detailView.setLineSpacing(0, 1.3f);
        texts.addView(detailView);
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (value != null && !value.isEmpty()) {
            TextView valueView = text(value, 13, colorText, Typeface.BOLD);
            valueView.setGravity(Gravity.END);
            valueView.setPadding(dp(12), 0, 0, 0);
            row.addView(valueView);
        }
        return row;
    }

    private LinearLayout fileRow(Scanner.MediaFile file) {
        String detail = formatDate(file.modifiedMillis) + " · " + file.direction.label
                + "\n" + file.path;
        return rowText(file.name, detail, formatBytes(file.sizeBytes));
    }

    private View divider() {
        View divider = new View(this);
        divider.setBackgroundColor(colorBorder);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                Math.max(1, dp(1) / 2)
        );
        params.leftMargin = dp(16);
        params.rightMargin = dp(16);
        divider.setLayoutParams(params);
        return divider;
    }

    private Button primaryButton(String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(14);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setTextColor(Color.WHITE);
        button.setAllCaps(false);
        button.setBackground(rounded(colorAccent, 16, colorAccent));
        button.setMinHeight(dp(50));
        return button;
    }

    private Button smallButton(String label, boolean selected) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(12);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setTextColor(selected ? colorAccent : colorMuted);
        button.setAllCaps(false);
        button.setBackground(rounded(
                selected ? colorAccentSoft : colorSurface,
                999,
                selected ? colorAccentSoft : colorBorder
        ));
        button.setPadding(dp(14), dp(8), dp(14), dp(8));
        return button;
    }

    private TextView text(String value, float sizeSp, int color, int style) {
        TextView textView = new TextView(this);
        textView.setText(value);
        textView.setTextSize(sizeSp);
        textView.setTextColor(color);
        textView.setTypeface(Typeface.DEFAULT, style);
        textView.setIncludeFontPadding(true);
        return textView;
    }

    private GradientDrawable rounded(int fill, int radiusDp, int stroke) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(radiusDp));
        if (stroke != Color.TRANSPARENT) {
            drawable.setStroke(Math.max(1, dp(1) / 2), stroke);
        }
        return drawable;
    }

    private LinearLayout withTopMargin(LinearLayout view, int marginDp) {
        LinearLayout.LayoutParams params = matchWrap();
        params.topMargin = dp(marginDp);
        view.setLayoutParams(params);
        return view;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
    }

    private LinearLayout.LayoutParams wrapContent() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private boolean isDarkTheme() {
        SharedPreferences preferences = getSharedPreferences(PREFS, MODE_PRIVATE);
        if (preferences.contains(PREF_DARK)) {
            return preferences.getBoolean(PREF_DARK, false);
        }
        int nightMode = getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        return nightMode == Configuration.UI_MODE_NIGHT_YES;
    }

    private void applyThemeColors() {
        if (isDarkTheme()) {
            colorBackground = Color.rgb(13, 20, 28);
            colorSurface = Color.rgb(21, 31, 42);
            colorMutedSurface = Color.rgb(28, 41, 55);
            colorText = Color.rgb(242, 246, 250);
            colorMuted = Color.rgb(159, 176, 193);
            colorBorder = Color.rgb(42, 57, 73);
            colorAccent = Color.rgb(108, 178, 255);
            colorAccentSoft = Color.rgb(23, 58, 94);
        } else {
            colorBackground = Color.rgb(247, 249, 252);
            colorSurface = Color.WHITE;
            colorMutedSurface = Color.rgb(238, 243, 248);
            colorText = Color.rgb(23, 33, 43);
            colorMuted = Color.rgb(104, 119, 137);
            colorBorder = Color.rgb(220, 229, 239);
            colorAccent = Color.rgb(47, 128, 237);
            colorAccentSoft = Color.rgb(220, 235, 255);
        }
        getWindow().setStatusBarColor(colorBackground);
        getWindow().setNavigationBarColor(colorBackground);
    }

    private String formatBytes(long bytes) {
        if (bytes < 1024L) return bytes + " B";
        String[] units = {"KB", "MB", "GB", "TB"};
        double value = bytes;
        int unit = -1;
        while (value >= 1024.0 && unit < units.length - 1) {
            value /= 1024.0;
            unit++;
        }
        if (value >= 100.0) {
            return String.format(Locale.US, "%.0f %s", value, units[unit]);
        }
        if (value >= 10.0) {
            return String.format(Locale.US, "%.1f %s", value, units[unit]);
        }
        return String.format(Locale.US, "%.2f %s", value, units[unit]);
    }

    private String formatCount(long count) {
        return String.format(Locale.US, "%,d", count);
    }

    private String formatDate(long millis) {
        if (millis <= 0) return "Unknown date";
        return new SimpleDateFormat("MMM d, yyyy", Locale.US).format(new Date(millis));
    }

    private String formatDateTime(long millis) {
        return new SimpleDateFormat("MMM d, yyyy HH:mm", Locale.US).format(new Date(millis));
    }
}
