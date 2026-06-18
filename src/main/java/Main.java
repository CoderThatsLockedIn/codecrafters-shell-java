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
        for (String directory : directories) {
            Path potentialFile = Paths.get(directory, command);
            if (Files.exists(potentialFile) && Files.isExecutable(potentialFile)) {
                return potentialFile.toAbsolutePath().toString().replace("\\", "/");
            }
        }
        return null;
    }

    private static ArrayList<String> parseArguments(String cmd) {
        ArrayList<String> args = new ArrayList<>();
        StringBuilder currentArg = new StringBuilder();

        boolean inSingleQuotes = false;
        boolean inDoubleQuotes = false;
        boolean hasContent = false; // Ensures empty quotes like "" are kept if needed

        for (int i = 0; i < cmd.length(); i++) {
            char c = cmd.charAt(i);

            if (inSingleQuotes) {
                if (c == '\'') {
                    inSingleQuotes = false; // Close single quote
                } else {
                    currentArg.append(c);
                }
            } else if (inDoubleQuotes) {
                if (c == '"') {
                    inDoubleQuotes = false; // Close double quote
                } else {
                    currentArg.append(c);
                }
            } else {
                // Outside of any quotes
                if (c == '\'') {
                    inSingleQuotes = true;
                    hasContent = true;
                } else if (c == '"') {
                    inDoubleQuotes = true;
                    hasContent = true;
                } else if (c == ' ' || c == '\t') {
                    // Spaces separate arguments ONLY when outside of quotes
                    if (currentArg.length() > 0 || hasContent) {
                        args.add(currentArg.toString());
                        currentArg.setLength(0);
                        hasContent = false;
                    }
                } else {
                    currentArg.append(c);
                    hasContent = true;
                }
            }
        }

        // Add the very last argument
        if (currentArg.length() > 0 || hasContent) {
            args.add(currentArg.toString());
        }

        return args;
    }

    public static void main(String[] args) throws Exception {
        Scanner sc = new Scanner(System.in);
        String homePath = System.getenv("HOME");
        Path currentRegistryDir = Paths.get(System.getProperty("user.dir")).toAbsolutePath();
        while (true) {
            System.out.print("$ ");
            String cmd = sc.nextLine();
            ArrayList<String> args = parseArguments(cmd);
            if (args.get(0).equals("exit")) {
                System.out.println(cmd);
                break;
            } else if (args.get(0).equals("echo")) {
                for (int i = 1; i < args.size(); i++) {
                    System.out.print(args.get(i));
                    if (i != args.size() - 1) {
                        System.out.print(" ");
                    }
                }
                System.out.println();

            } else if (args.get(0).equals("type")) {
                if (cmd.substring(5).equals("echo") || cmd.substring(5).equals("exit")
                        || cmd.substring(5).equals("type") || cmd.substring(5).equals("pwd")
                        || cmd.substring(5).equals("cd")) {
                    System.out.println(cmd.substring(5) + " is a shell builtin");
                } else {
                    String targetCmd = cmd.substring(5);
                    String fullPath = getCommandPath(targetCmd);
                    if (fullPath == null) {
                        System.out.println(targetCmd + ": not found");
                    } else {
                        System.out.println(targetCmd + " is " + fullPath);
                    }

                }
            } else if (args.get(0).trim().equals("pwd")) {
                System.out.println(currentRegistryDir);
            } else if (args.get(0).equals("cd ")) {
                if (cmd.substring(3).equals("~")) {
                    Path targetDir = currentRegistryDir.resolve(homePath).normalize();
                    currentRegistryDir = targetDir.toAbsolutePath();
                } else {
                    Path targetDir = currentRegistryDir.resolve(cmd.substring(3)).normalize();

                    if (Files.notExists(targetDir)) {
                        System.out.println("cd: " + cmd.substring(3) + ": No such file or directory");
                    } else {
                        currentRegistryDir = targetDir.toAbsolutePath();
                    }
                }

            } else if (args.get(0).equals("cat")) {
                for (int i = 1; i < args.size(); i++) {
                    Path filePath = Path.of(args.get(i));
                    try {
                        String content = Files.readString(filePath);
                        System.out.print(content);
                    } catch (IOException e) {
                        System.out.println("An error occurred while reading the file: " + e.getMessage());
                    }
                }
                System.out.println();
            }

            else {
                String[] cmdsAndArgs = cmd.split("\\s+");
                String mainCmd = cmdsAndArgs[0];
                String fullPath = getCommandPath(mainCmd);
                if (fullPath == null)
                    System.out.println(mainCmd + ": not found");
                else {
                    try {
                        ProcessBuilder processBuilder = new ProcessBuilder(cmdsAndArgs);
                        processBuilder.inheritIO();
                        Process process = processBuilder.start();
                        process.waitFor();
                    } catch (Exception e) {
                        System.out.println(mainCmd + ": execution failed");
                    }
                }
            }
        }
    }
}
