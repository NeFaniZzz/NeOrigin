package com.nefanizzz.neorigin;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.InputStreamReader;

public class ShellUtils {

    public interface Callback {
        void onComplete(boolean success, String output);
    }

    public static boolean runRootCommand(String command) {
        try {
            Process process = Runtime.getRuntime().exec("su");
            DataOutputStream os = new DataOutputStream(process.getOutputStream());
            os.writeBytes(command + "\n");
            os.flush();
            os.writeBytes("exit\n");
            os.flush();
            int code = process.waitFor();
            return code == 0;
        } catch (Throwable t) {
            return false;
        }
    }

    public static void runRootCommandAsync(final String command, final Callback callback) {
        new Thread(() -> {
            try {
                Process process = Runtime.getRuntime().exec("su");
                DataOutputStream os = new DataOutputStream(process.getOutputStream());
                os.writeBytes(command + "\n");
                os.flush();
                os.writeBytes("exit\n");
                os.flush();
                BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line).append("\n");
                }
                int code = process.waitFor();
                if (callback != null) {
                    callback.onComplete(code == 0, sb.toString().trim());
                }
            } catch (Throwable t) {
                if (callback != null) {
                    callback.onComplete(false, t.getMessage());
                }
            }
        }).start();
    }

    public static String getSetting(String namespace, String key) {
        try {
            Process process = Runtime.getRuntime().exec(new String[]{"settings", "get", namespace, key});
            BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
            String res = reader.readLine();
            process.waitFor();
            return res != null ? res.trim() : "";
        } catch (Throwable t) {
            return "";
        }
    }
}
