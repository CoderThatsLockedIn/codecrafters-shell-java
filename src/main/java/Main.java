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
                    String fullPath = getCommandPath(cmd.substring(5));
                    if (fullPath == null) {
                        System.out.println(cmd + ": not found");
                    }
                    else {
                        System.out.println(cmd + "is" + fullPath);
                    }

                }
            } else {
                System.out.println(cmd + ": not found");
            }
        }

        sc.close();
    }
}
