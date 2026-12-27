package id.resilien.romcleaner;

import java.io.File;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Read-only storage scanner.
 *
 * This class intentionally contains no deletion, moving, renaming, or writing
 * operations. It only traverses directories and reads file metadata.
 */
public final class Scanner {
    private Scanner() {}

    public enum Direction {
        RECEIVED("Received"),
        SENT("Sent"),
        PRIVATE("Private");

        public final String label;

        Direction(String label) {
            this.label = label;
        }
    }

    public static final class MediaFile {
        public final String category;
        public final Direction direction;
        public final String name;
        public final String path;
        public final long sizeBytes;
        public final long modifiedMillis;

        MediaFile(String category, Direction direction, File file) {
            this.category = category;
            this.direction = direction;
            this.name = file.getName();
            this.path = file.getAbsolutePath();
            this.sizeBytes = Math.max(0L, file.length());
            this.modifiedMillis = file.lastModified();
        }
    }

    public static final class CategorySummary {
        public final String name;
        public long fileCount;
        public long sizeBytes;
        public final Map<Direction, Long> countByDirection = new HashMap<>();
        public final Map<Direction, Long> sizeByDirection = new HashMap<>();

        CategorySummary(String name) {
            this.name = name;
            for (Direction direction : Direction.values()) {
                countByDirection.put(direction, 0L);
                sizeByDirection.put(direction, 0L);
            }
        }

        void add(MediaFile file) {
            fileCount++;
            sizeBytes += file.sizeBytes;
            countByDirection.put(file.direction, countByDirection.get(file.direction) + 1L);
            sizeByDirection.put(file.direction, sizeByDirection.get(file.direction) + file.sizeBytes);
        }
    }

    public static final class FolderSummary {
        public final String name;
        public final String path;
        public long fileCount;
        public long sizeBytes;
        public long inaccessibleDirectories;

        FolderSummary(File folder) {
            this.name = folder.getName();
            this.path = folder.getAbsolutePath();
        }
    }

    public static final class Result {
        public final List<File> whatsAppMediaRoots = new ArrayList<>();
        public final List<MediaFile> whatsAppFiles = new ArrayList<>();
        public final Map<String, CategorySummary> categories = new LinkedHashMap<>();
        public final List<FolderSummary> topFolders = new ArrayList<>();
        public long whatsAppFileCount;
        public long whatsAppSizeBytes;
        public long inaccessibleDirectories;
        public long scannedAtMillis;

        Result() {
            for (String category : CATEGORY_ORDER) {
                categories.put(category, new CategorySummary(category));
            }
        }
    }

    public static final String[] CATEGORY_ORDER = {
            "Videos",
            "Images",
            "Documents",
            "Audio",
            "Voice notes",
            "Video notes",
            "Statuses",
            "GIFs",
            "Stickers",
            "Wallpapers",
            "Profile photos",
            "Other media"
    };

    private static final Map<String, String> FOLDER_TO_CATEGORY = new HashMap<>();

    static {
        FOLDER_TO_CATEGORY.put("whatsapp video", "Videos");
        FOLDER_TO_CATEGORY.put("whatsapp images", "Images");
        FOLDER_TO_CATEGORY.put("whatsapp documents", "Documents");
        FOLDER_TO_CATEGORY.put("whatsapp audio", "Audio");
        FOLDER_TO_CATEGORY.put("whatsapp voice notes", "Voice notes");
        FOLDER_TO_CATEGORY.put("whatsapp video notes", "Video notes");
        FOLDER_TO_CATEGORY.put(".statuses", "Statuses");
        FOLDER_TO_CATEGORY.put("whatsapp statuses", "Statuses");
        FOLDER_TO_CATEGORY.put("whatsapp animated gifs", "GIFs");
        FOLDER_TO_CATEGORY.put("whatsapp stickers", "Stickers");
        FOLDER_TO_CATEGORY.put("whatsapp wallpapers", "Wallpapers");
        FOLDER_TO_CATEGORY.put("whatsapp profile photos", "Profile photos");
    }

    public static Result scan(File externalStorageRoot) {
        Result result = new Result();
        result.scannedAtMillis = System.currentTimeMillis();

        List<File> roots = findWhatsAppMediaRoots(externalStorageRoot);
        result.whatsAppMediaRoots.addAll(roots);
        for (File root : roots) {
            scanWhatsAppRoot(root, result);
        }

        Collections.sort(result.whatsAppFiles, new Comparator<MediaFile>() {
            @Override
            public int compare(MediaFile a, MediaFile b) {
                return Long.compare(b.sizeBytes, a.sizeBytes);
            }
        });

        scanTopFolders(externalStorageRoot, result);
        return result;
    }

    static List<File> findWhatsAppMediaRoots(File externalStorageRoot) {
        String[] relativePaths = {
                "Android/media/com.whatsapp/WhatsApp/Media",
                "Android/media/com.whatsapp.w4b/WhatsApp Business/Media",
                "WhatsApp/Media",
                "WhatsApp Business/Media"
        };

        List<File> roots = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String relativePath : relativePaths) {
            File candidate = new File(externalStorageRoot, relativePath);
            if (!candidate.isDirectory()) continue;
            String key = canonicalPath(candidate);
            if (seen.add(key)) {
                roots.add(candidate);
            }
        }
        return roots;
    }

    private static void scanWhatsAppRoot(File mediaRoot, Result result) {
        File[] children = mediaRoot.listFiles();
        if (children == null) {
            result.inaccessibleDirectories++;
            return;
        }

        for (File child : children) {
            if (child.isFile()) {
                addWhatsAppFile(result, "Other media", Direction.RECEIVED, child);
                continue;
            }
            if (!child.isDirectory() || isSymbolicLink(child)) continue;

            String folderName = child.getName().toLowerCase(Locale.US);
            if (folderName.equals("databases") || folderName.equals("backups")) {
                continue;
            }

            String category = FOLDER_TO_CATEGORY.get(folderName);
            if (category == null) {
                category = "Other media";
            }
            scanCategoryDirectory(child, category, Direction.RECEIVED, result);
        }
    }

    private static void scanCategoryDirectory(
            File directory,
            String category,
            Direction inheritedDirection,
            Result result
    ) {
        ArrayDeque<File> stack = new ArrayDeque<>();
        ArrayDeque<Direction> directions = new ArrayDeque<>();
        stack.push(directory);
        directions.push(inheritedDirection);

        while (!stack.isEmpty()) {
            File current = stack.pop();
            Direction direction = directions.pop();
            File[] children = current.listFiles();
            if (children == null) {
                result.inaccessibleDirectories++;
                continue;
            }

            for (File child : children) {
                if (child.isFile()) {
                    addWhatsAppFile(result, category, direction, child);
                } else if (child.isDirectory() && !isSymbolicLink(child)) {
                    String name = child.getName().toLowerCase(Locale.US);
                    if (name.equals("databases") || name.equals("backups")) {
                        continue;
                    }
                    Direction childDirection = direction;
                    if (name.equals("sent")) {
                        childDirection = Direction.SENT;
                    } else if (name.equals("private")) {
                        childDirection = Direction.PRIVATE;
                    }
                    stack.push(child);
                    directions.push(childDirection);
                }
            }
        }
    }

    private static void addWhatsAppFile(
            Result result,
            String category,
            Direction direction,
            File file
    ) {
        MediaFile mediaFile = new MediaFile(category, direction, file);
        result.whatsAppFiles.add(mediaFile);
        result.whatsAppFileCount++;
        result.whatsAppSizeBytes += mediaFile.sizeBytes;
        result.categories.get(category).add(mediaFile);
    }

    private static void scanTopFolders(File externalStorageRoot, Result result) {
        File[] children = externalStorageRoot.listFiles();
        if (children == null) {
            result.inaccessibleDirectories++;
            return;
        }

        for (File child : children) {
            if (!child.isDirectory() || isSymbolicLink(child)) continue;
            FolderSummary summary = new FolderSummary(child);
            scanFolder(child, summary);
            result.topFolders.add(summary);
            result.inaccessibleDirectories += summary.inaccessibleDirectories;
        }

        Collections.sort(result.topFolders, new Comparator<FolderSummary>() {
            @Override
            public int compare(FolderSummary a, FolderSummary b) {
                return Long.compare(b.sizeBytes, a.sizeBytes);
            }
        });
    }

    private static void scanFolder(File root, FolderSummary summary) {
        ArrayDeque<File> stack = new ArrayDeque<>();
        stack.push(root);

        while (!stack.isEmpty()) {
            File current = stack.pop();
            File[] children = current.listFiles();
            if (children == null) {
                summary.inaccessibleDirectories++;
                continue;
            }
            for (File child : children) {
                if (child.isFile()) {
                    summary.fileCount++;
                    summary.sizeBytes += Math.max(0L, child.length());
                } else if (child.isDirectory() && !isSymbolicLink(child)) {
                    stack.push(child);
                }
            }
        }
    }

    private static boolean isSymbolicLink(File file) {
        try {
            return !file.getAbsolutePath().equals(file.getCanonicalPath())
                    && file.getParentFile() != null
                    && !new File(file.getParentFile().getCanonicalPath(), file.getName())
                            .getPath().equals(file.getCanonicalPath());
        } catch (IOException e) {
            return true;
        }
    }

    private static String canonicalPath(File file) {
        try {
            return file.getCanonicalPath();
        } catch (IOException e) {
            return file.getAbsolutePath();
        }
    }
}
