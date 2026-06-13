import java.util.*;
import java.io.*;
import java.nio.file.*;

public class Main {
    private static String getCommandPath(String command) {
        String rawPath = System.getenv("PATH");
        if (rawPath == null || rawPath.isEmpty()) {
            return null;
        }
        String[] directories = rawPath.split(File.pathSeparator);
        for (String directory: directories) {
            Path potentialFile = Paths.get(directory, command);
            if (Files.exists(potentialFile) && Files.isExecutable(potentialFile)) {
                return potentialFile.toAbsolutePath().toString().replace("\\", "/");
            }
        }
        return null;
    }

    public static void main(String[] args) throws Exception {
        Scanner sc = new Scanner(System.in);
        while (true) {
            System.out.print("$ ");
            String cmd = sc.nextLine();
            if (cmd.equals("exit")) {
                System.out.println(cmd);
                break;
            } 
            else if (cmd.startsWith("echo ")) {
                System.out.println(cmd.substring(5));
            } 
            else if (cmd.startsWith("type ")) {
                if (cmd.substring(5).equals("echo") || cmd.substring(5).equals("exit")
                        || cmd.substring(5).equals("type")) {
                    System.out.println(cmd.substring(5) + " is a shell builtin");
                } 
                else {
                    String targetCmd = cmd.substring(5);
                    String fullPath = getCommandPath(targetCmd);
                    if (fullPath == null) {
                        System.out.println(targetCmd + ": not found");
                    }
                    else {
                        System.out.println(targetCmd + " is " + fullPath);
                    }

                }
            } 
            else {
                String[] cmdsAndArgs = cmd.split(" ");
                String mainCmd = cmdsAndArgs[0];
                String fullPath = getCommandPath(mainCmd);
                if (fullPath == null) System.out.println(mainCmd + ": not found");
                else {
                    cmdsAndArgs[0] = fullPath;
                    ProcessBuilder processBuilder = new ProcessBuilder(cmdsAndArgs);
                    processBuilder.start();
                    processBuilder.redirectErrorStream(true);
                    try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                        String line;
                        while ((line = reader.readLine()) != null) {
                            System.out.println(line);
                        }
                        int exitCode = process.waitFor();
                    }
                    catch (Exception e) {
                        e.printStackTrace();
                    }
                }
            }
        }

        sc.close();
    }
}
