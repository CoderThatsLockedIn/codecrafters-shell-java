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

    public static void main(String[] args) throws Exception {
        Scanner sc = new Scanner(System.in);
        String homePath = System.getenv("HOME");
        Path currentRegistryDir = Paths.get(System.getProperty("user.dir")).toAbsolutePath();
        while (true) {
            System.out.print("$ ");
            String cmd = sc.nextLine();

            if (cmd.equals("exit")) {
                System.out.println(cmd);
                break;
            } else if (cmd.startsWith("echo ")) {
                StringBuilder toBePrinted = new StringBuilder();
                boolean includeFirstSpace = false;
                boolean includeSpaces = false;
                for (int i = 0; i < cmd.substring(5).length(); i++) {
                    if (cmd.substring(5).charAt(i) == '\'' || cmd.substring(5).charAt(i) == '"') {
                        includeSpaces = !includeSpaces;
                        if (!includeSpaces) {
                            includeFirstSpace = false;
                        }
                    } else if (cmd.substring(5).charAt(i) == ' ') {
                        if (includeSpaces == true) {
                            toBePrinted.append(' ');
                        } else {
                            if (!includeFirstSpace) {
                                includeFirstSpace = true;
                                toBePrinted.append(' ');
                            }
                        }
                    } else {
                        toBePrinted.append(cmd.substring(5).charAt(i));
                    }

                }
                System.out.println(toBePrinted.toString());

            } else if (cmd.startsWith("type ")) {
                if (cmd.substring(5).equals("echo") || cmd.substring(5).equals("exit")
                        || cmd.substring(5).equals("type") || cmd.substring(5).equals("pwd")
                        || cmd.substring(5).equals("cd") || cmd.substring(5).equals("cat")) {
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
            } else if (cmd.trim().equals("pwd")) {
                System.out.println(currentRegistryDir);
            } else if (cmd.startsWith("cd ")) {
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

            } else if (cmd.startsWith("cat ")) {
                ArrayList<String> filePaths = new ArrayList<>();
                boolean isFilePath = false;
                StringBuilder curFilePath = new StringBuilder();

                // 2. Look only at the arguments AFTER "cat "
                String arguments = cmd.substring(4);

                for (int i = 0; i < arguments.length(); i++) {
                    char c = arguments.charAt(i);

                    if (c == '\'') {
                        if (!isFilePath) {
                            isFilePath = true;
                        } else {
                            isFilePath = false;
                            filePaths.add(curFilePath.toString());
                            curFilePath.setLength(0);
                        }
                    } else if (isFilePath) {
                        // 3. ONLY add characters if we are inside single quotes
                        curFilePath.append(c);
                    }
                }

                // 4. Print the files
                for (int i = 0; i < filePaths.size(); i++) {
                    Path filePath = Path.of(filePaths.get(i));
                    try {
                        String content = Files.readString(filePath);

                        // 1. Print the content.
                        System.out.print(content);

                        // 2. Add a new line after the file content ends so the next file starts fresh
                        if (i != filePaths.size() - 1) {
                            System.out.print(" ");
                        }
                    } catch (IOException e) {
                        System.out.println("An error occurred while reading the file: " + e.getMessage());
                    }
                }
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

        sc.close();
    }
}
