import java.util.*;
import java.io.*;
import java.nio.file.*;

public class Main {
    // Helper class to store clean arguments and target redirection file
    private static class RedirectionConfig {
        ArrayList<String> cleanArgs = new ArrayList<>();
        String stdoutFile = null;
    }

    private static String getCommandPath(String command) {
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
                if (c == '\\') {
                    if (i + 1 < cmd.length()) {
                        char nextChar = cmd.charAt(i + 1);
                        if (nextChar == '"' || nextChar == '\\') {
                            currentArg.append(nextChar);
                            i++;
                        } else {
                            currentArg.append(c);
                        }
                    } else {
                        currentArg.append(c);
                    }
                } else if (c == '"') {
                    inDoubleQuotes = false;
                } else {
                    currentArg.append(c);
                }
            } else {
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

            if (arg.equals(">") || arg.equals("1>")) {
                if (i + 1 < parsedArgs.size()) {
                    config.stdoutFile = parsedArgs.get(i + 1);
                    i++; 
                }
            }
            else if (arg.startsWith("1>") && arg.length() > 2) {
                config.stdoutFile = arg.substring(2);
            }
            else if (arg.startsWith(">") && arg.length() > 1) {
                config.stdoutFile = arg.substring(1);
            }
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
            if (!sc.hasNextLine()) break;
            String cmd = sc.nextLine();

            ArrayList<String> rawArgs = parseArguments(cmd);
            if (rawArgs.isEmpty()) {
                continue;
            }

            // Extract redirection markers from arguments
            RedirectionConfig redir = extractRedirection(rawArgs);
            ArrayList<String> parsedArgs = redir.cleanArgs;

            if (parsedArgs.isEmpty()) {
                continue;
            }

            String mainCmd = parsedArgs.get(0);

            // Setup a PrintStream for standard output handling (file vs console)
            PrintStream originalOut = System.out;
            PrintStream outStream = originalOut;

            if (redir.stdoutFile != null) {
                try {
                    Path outPath = currentRegistryDir.resolve(redir.stdoutFile).normalize();
                    // Create parent directories if they don't exist
                    if (outPath.getParent() != null) {
                        Files.createDirectories(outPath.getParent());
                    }
                    outStream = new PrintStream(Files.newOutputStream(outPath));
                } catch (IOException e) {
                    System.err.println("Redirection failed: " + e.getMessage());
                    continue;
                }
            }

            if (mainCmd.equals("exit")) {
                if (outStream != originalOut) outStream.close();
                break;
            } else if (mainCmd.equals("echo")) {
                for (int i = 1; i < parsedArgs.size(); i++) {
                    outStream.print(parsedArgs.get(i));
                    if (i != parsedArgs.size() - 1) {
                        outStream.print(" ");
                    }
                }
                outStream.println();
            } else if (mainCmd.equals("type")) {
                if (parsedArgs.size() < 2) {
                    outStream.println("type: missing operand");
                } else {
                    String targetCmd = parsedArgs.get(1);
                    if (targetCmd.equals("echo") || targetCmd.equals("exit")
                            || targetCmd.equals("type") || targetCmd.equals("pwd")
                            || targetCmd.equals("cd")) {
                        outStream.println(targetCmd + " is a shell builtin");
                    } else {
                        String fullPath = getCommandPath(targetCmd);
                        if (fullPath == null) {
                            outStream.println(targetCmd + ": not found");
                        } else {
                            outStream.println(targetCmd + " is " + fullPath);
                        }
                    }
                }
            } else if (mainCmd.equals("pwd")) {
                outStream.println(currentRegistryDir);
            } else if (mainCmd.equals("cd")) {
                if (parsedArgs.size() < 2 || parsedArgs.get(1).equals("~")) {
                    currentRegistryDir = Paths.get(homePath).toAbsolutePath();
                } else {
                    String targetPathStr = parsedArgs.get(1);
                    Path targetDir = currentRegistryDir.resolve(targetPathStr).normalize();

                    if (Files.notExists(targetDir)) {
                        System.err.println("cd: " + targetPathStr + ": No such file or directory");
                    } else {
                        currentRegistryDir = targetDir.toAbsolutePath();
                    }
                }
            } else if (mainCmd.equals("cat")) {
                StringBuilder allContent = new StringBuilder();
                for (int i = 1; i < parsedArgs.size(); i++) {
                    Path filePath = currentRegistryDir.resolve(parsedArgs.get(i)).normalize();
                    if (Files.notExists(filePath)) {
                        System.err.println("cat: " + parsedArgs.get(i) + ": No such file or directory");
                    } else {
                        try {
                            String content = Files.readString(filePath);
                            allContent.append(content);
                        } catch (IOException e) {
                            System.err.println("An error occurred while reading the file: " + e.getMessage());
                        }
                    }
                }
                outStream.print(allContent.toString());
            } else {
                String fullPath = getCommandPath(mainCmd);
                if (fullPath == null) {
                    System.err.println(mainCmd + ": not found");
                } else {
                    try {
                        ProcessBuilder processBuilder = new ProcessBuilder(parsedArgs);
                        
                        if (redir.stdoutFile != null) {
                            Path outPath = currentRegistryDir.resolve(redir.stdoutFile).normalize();
                            processBuilder.redirectOutput(outPath.toFile());
                            processBuilder.redirectError(ProcessBuilder.Redirect.INHERIT); 
                        } else {
                            processBuilder.inheritIO();
                        }

                        Process process = processBuilder.start();
                        process.waitFor();
                    } catch (Exception e) {
                        System.err.println(mainCmd + ": execution failed");
                    }
                }
            }

            // Close the stream if it was mapped to a file
            if (outStream != originalOut) {
                outStream.close();
            }
        }
        sc.close();
    }
}