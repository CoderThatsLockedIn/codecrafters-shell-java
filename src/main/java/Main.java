import java.util.*;
import java.io.*;
import java.nio.file.*;

public class Main {
    private static String getCommandPath(String command) {
        // If it's an absolute path or direct file reference, check it directly
        static class RedirectionConfig {
            String stdoutFile = null;
            ArrayList<String> cleanArgs = new ArrayList<>();
        }

        Path directPath = Paths.get(command);
        if (Files.exists(directPath) && Files.isExecutable(directPath)) {
            return directPath.toAbsolutePath().toString().replace("\\", "/");
        }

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
        boolean hasContent = false;
        boolean isEscaped = false;

        for (int i = 0; i < cmd.length(); i++) {
            char c = cmd.charAt(i);

            // 1. Handle backslash escaping OUTSIDE of any quotes
            if (isEscaped) {
                currentArg.append(c);
                hasContent = true;
                isEscaped = false;
                continue;
            }

            if (inSingleQuotes) {
                if (c == '\'') {
                    inSingleQuotes = false;
                } else {
                    currentArg.append(c);
                }
            } else if (inDoubleQuotes) {
                // 2. Handle backslash escaping INSIDE double quotes
                if (c == '\\') {
                    // Peek at the very next character if it exists
                    if (i + 1 < cmd.length()) {
                        char nextChar = cmd.charAt(i + 1);
                        // Rules: Only escape if the next char is " or \
                        if (nextChar == '"' || nextChar == '\\') {
                            currentArg.append(nextChar); // Add the escaped character literally
                            i++; // Skip the next character since we just consumed it
                        } else {
                            currentArg.append(c); // Treat backslash literally for any other char (like \n)
                        }
                    } else {
                        currentArg.append(c); // Trailing backslash
                    }
                } else if (c == '"') {
                    inDoubleQuotes = false; // Closing double quote
                } else {
                    currentArg.append(c);
                }
            } else {
                // Outside of any quotes
                if (c == '\\') {
                    isEscaped = true;
                } else if (c == '\'') {
                    inSingleQuotes = true;
                    hasContent = true;
                } else if (c == '"') {
                    inDoubleQuotes = true;
                    hasContent = true;
                } else if (c == ' ' || c == '\t') {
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

        if (currentArg.length() > 0 || hasContent) {
            args.add(currentArg.toString());
        }

        return args;
    }

    private static RedirectionConfig extractRedirection(ArrayList<String> parsedArgs) {
        RedirectionConfig config = new RedirectionConfig();

        for (int i = 0; i < parsedArgs.size(); i++) {
            String arg = parsedArgs.get(i);

            // Scenario 1: Exact match with spaces around it -> "echo hello > file.txt"
            if (arg.equals(">") || arg.equals("1>")) {
                if (i + 1 < parsedArgs.size()) {
                    config.stdoutFile = parsedArgs.get(i + 1);
                    i++; // Skip the filename argument
                }
            }
            // Scenario 2: Attached directly to the descriptor -> "echo hello
            // 1>/tmp/file.txt"
            else if (arg.startsWith("1>") && arg.length() > 2) {
                config.stdoutFile = arg.substring(2);
            }
            // Scenario 3: Attached directly to the raw operator -> "echo hello
            // >/tmp/file.txt"
            else if (arg.startsWith(">") && arg.length() > 1) {
                config.stdoutFile = arg.substring(1);
            }
            // Normal argument, keep it!
            else {
                config.cleanArgs.add(arg);
            }
        }

        return config;
    }

    public static void main(String[] args) throws Exception {
        Scanner sc = new Scanner(System.in);
        String homePath = System.getenv("HOME");
        Path currentRegistryDir = Paths.get(System.getProperty("user.dir")).toAbsolutePath();

        while (true) {
            System.out.print("$ ");
            String cmd = sc.nextLine();

            // 1. Rename this variable to 'parsedArgs' to avoid the duplicate name error!
            ArrayList<String> parsedArgs = parseArguments(cmd);

            if (parsedArgs.isEmpty()) {
                continue;
            }

            String mainCmd = parsedArgs.get(0);

            if (mainCmd.equals("exit")) {
                break;
            } else if (mainCmd.equals("echo")) {
                for (int i = 1; i < parsedArgs.size(); i++) {
                    System.out.print(parsedArgs.get(i));
                    if (i != parsedArgs.size() - 1) {
                        System.out.print(" ");
                    }
                }
                System.out.println();
            } else if (mainCmd.equals("type")) {
                if (parsedArgs.size() < 2) {
                    System.out.println("type: missing operand");
                    continue;
                }
                String targetCmd = parsedArgs.get(1);
                if (targetCmd.equals("echo") || targetCmd.equals("exit")
                        || targetCmd.equals("type") || targetCmd.equals("pwd")
                        || targetCmd.equals("cd")) {
                    System.out.println(targetCmd + " is a shell builtin");
                } else {
                    String fullPath = getCommandPath(targetCmd);
                    if (fullPath == null) {
                        System.out.println(targetCmd + ": not found");
                    } else {
                        System.out.println(targetCmd + " is " + fullPath);
                    }
                }
            } else if (mainCmd.equals("pwd")) {
                System.out.println(currentRegistryDir);
            } else if (mainCmd.equals("cd")) {
                if (parsedArgs.size() < 2 || parsedArgs.get(1).equals("~")) {
                    currentRegistryDir = Paths.get(homePath).toAbsolutePath();
                } else {
                    String targetPathStr = parsedArgs.get(1);
                    Path targetDir = currentRegistryDir.resolve(targetPathStr).normalize();

                    if (Files.notExists(targetDir)) {
                        System.out.println("cd: " + targetPathStr + ": No such file or directory");
                    } else {
                        currentRegistryDir = targetDir.toAbsolutePath();
                    }
                }
            } else if (mainCmd.equals("cat")) {
                StringBuilder allContent = new StringBuilder();

                // 1. Gather all file contents into one string
                for (int i = 1; i < parsedArgs.size(); i++) {
                    Path filePath = currentRegistryDir.resolve(parsedArgs.get(i)).normalize();
                    try {
                        String content = Files.readString(filePath);
                        allContent.append(content);
                    } catch (IOException e) {
                        System.out.println("An error occurred while reading the file: " + e.getMessage());
                    }
                }

                // 2. Print the content exactly as it is
                System.out.print(allContent.toString());

                // 3. DO NOT add any extra System.out.println() here.
                // The loop will go back to the top and print "$ " immediately.
            } else {
                // 1. The mainCmd is already perfectly quote-stripped by your parser!
                String fullPath = getCommandPath(mainCmd);

                if (fullPath == null) {
                    System.out.println(mainCmd + ": not found");
                } else {
                    try {
                        // 2. Pass the entire pre-parsed array to ProcessBuilder.
                        // This prevents Java from splitting your executable name on spaces.
                        ProcessBuilder processBuilder = new ProcessBuilder(parsedArgs);
                        processBuilder.inheritIO();
                        Process process = processBuilder.start();
                        process.waitFor();
                    } catch (Exception e) {
                        System.out.println(mainCmd + ": execution failed");
                    }
                }
            }

        }
        sc.close();
    }

}
