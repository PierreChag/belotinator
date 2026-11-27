package com.poulpinou.belotinator.core;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.util.AtomicFile;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Small helper around the app private storage. All the data is saved as JSON files.
 * Writes are atomic so that a crash during a save can never corrupt a game.
 */
public final class Storage {

    private static final String TAG = "Storage";
    public static final String PLAYERS_LIST_FILE_NAME = "players_list.json";
    public static final String BELOTES_FOLDER_NAME = "belotes";
    private static final String JSON_EXTENSION = ".json";

    @Nullable
    private static File mainDirectory;

    private Storage() {}

    /**
     * Must be called once, before anything else, by the Application.
     * @param directory the private files directory of the app.
     */
    public static void init(@Nullable File directory) {
        mainDirectory = directory;
    }

    @Nullable
    public static File getMainDirectory() {
        return mainDirectory;
    }

    /**
     * @return the directory where the Belote games are saved, created if needed. Null if unavailable.
     */
    @Nullable
    public static File getBelotesDirectory() {
        if (mainDirectory == null) {
            return null;
        }
        File dir = new File(mainDirectory, BELOTES_FOLDER_NAME);
        if (!dir.exists() && !dir.mkdirs()) {
            Log.e(TAG, "Unable to create the directory " + dir);
            return null;
        }
        return dir;
    }

    /**
     * @param directory where the files are located.
     * @return a map "file name -> file content" of every JSON file of the directory, sorted by file name.
     */
    @NonNull
    public static Map<String, String> readAllJsonFiles(@Nullable File directory) {
        Map<String, String> result = new LinkedHashMap<>();
        if (directory == null) {
            return result;
        }
        File[] files = directory.listFiles((dir, name) -> name.endsWith(JSON_EXTENSION));
        if (files == null) {
            return result;
        }
        Arrays.sort(files);
        for (File file : files) {
            String content = readFile(directory, file.getName());
            if (content != null) {
                result.put(file.getName(), content);
            }
        }
        return result;
    }

    /**
     * @return the content of the file, or null if it doesn't exist or can't be read.
     */
    @Nullable
    public static String readFile(@Nullable File directory, @NonNull String fileName) {
        if (directory == null) {
            return null;
        }
        File file = new File(directory, fileName);
        AtomicFile atomicFile = new AtomicFile(file);
        if (!file.exists() && !atomicFile.getBaseFile().exists()) {
            return null;
        }
        try {
            return new String(atomicFile.readFully(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            Log.e(TAG, "Error reading file: " + fileName, e);
            return null;
        }
    }

    /**
     * Saves the content in the file atomically (the previous version is kept if the write fails).
     */
    public static void writeFile(@Nullable File directory, @NonNull String fileName, @NonNull String content) {
        if (directory == null) {
            return;
        }
        AtomicFile atomicFile = new AtomicFile(new File(directory, fileName));
        FileOutputStream stream = null;
        try {
            stream = atomicFile.startWrite();
            stream.write(content.getBytes(StandardCharsets.UTF_8));
            atomicFile.finishWrite(stream);
        } catch (IOException e) {
            Log.e(TAG, "Error saving file: " + fileName, e);
            if (stream != null) {
                atomicFile.failWrite(stream);
            }
        }
    }

    /**
     * Deletes the file with the given name in the directory.
     */
    public static void deleteFile(@Nullable File directory, @Nullable String fileName) {
        if (directory == null || fileName == null || fileName.isEmpty()) {
            return;
        }
        new AtomicFile(new File(directory, fileName)).delete();
    }
}
