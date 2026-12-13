package pharmacy.auth;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;

// Saves and reads login and account activity in a plain text log file.
public class ActivityLog {

    private static final String LOG_FOLDER = "logs";
    private static final String LOG_FILE = LOG_FOLDER + File.separator + "activity_log.txt";
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static void record(String username, String action) {
        BufferedWriter writer = null;
        try {
            File folder = new File(LOG_FOLDER);
            if (!folder.exists()) {
                folder.mkdirs();
            }
            String time = LocalDateTime.now().format(FORMAT);
            writer = new BufferedWriter(new FileWriter(LOG_FILE, true));
            writer.write("[" + time + "] " + username + " - " + action);
            writer.newLine();
        } catch (IOException e) {
            System.err.println("Could not write activity log: " + e.getMessage());
        } finally {
            if (writer != null) {
                try {
                    writer.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    public static ArrayList<String> readLogs() {
        ArrayList<String> lines = new ArrayList<>();
        File file = new File(LOG_FILE);
        if (!file.exists()) {
            return lines;
        }

        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new FileReader(file));
            String line;
            while ((line = reader.readLine()) != null) {
                lines.add(line);
            }
        } catch (IOException e) {
            lines.add("Error reading log file: " + e.getMessage());
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (IOException ignored) {
                }
            }
        }
        return lines;
    }
}
