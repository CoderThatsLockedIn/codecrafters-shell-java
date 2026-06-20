import java.util.*;
import java.io.*;
import java.nio.file.*;

public class Main {

    private static class Job {
        int id;
        long pid;
        String command;
        String status = "Running";
        Process process;

        Job(int id, long pid, String command, Process process) {
            this.id = id;
            this.pid = pid;
            this.command = command;
            this.process = process;
        }
    }

    private static List<Job> activeJobs = new ArrayList<>();

    private static void reapJobs(PrintStream outStream, boolean printOnlyDone) {
        for (Job job : activeJobs) {
            if (job.process != null && !job.process.isAlive() && job.status.equals("Running")) {
                job.status = "Done";
            }
        }

        int totalActive = activeJobs.size();
        List<Job> toRemove = new ArrayList<>();

        for (int i = 0; i < totalActive; i++) {
            Job job = activeJobs.get(i);
            char marker = ' ';
            if (i == totalActive - 1) {
                marker = '+';
            } else if (i == totalActive - 2) {
                marker = '-';
            }

            if (printOnlyDone && !job.status.equals("Done")) {
                continue;
            }
            
            String statusField = String.format("%-24s", job.status);
            String printCmd = job.command;
            
            if (job.status.equals("Done")) {
                toRemove.add(job);
                if (printCmd.endsWith("&")) {
                    printCmd = printCmd.substring(0, printCmd.length() - 1).trim();
                }
            }
            outStream.println("[" + job.id + "]" + marker + "  " + statusField + printCmd);
        }
        activeJobs.removeAll(toRemove);
    }

    private static class RedirectionConfig {
        ArrayList<String> cleanArgs = new ArrayList<>();
        String stdoutFile = null;
        boolean appendStdout = false;
        String stderrFile = null;
        boolean appendStderr = false;
    }

    private static boolean isBuiltIn(String cmd) {
        return cmd.equals("echo") || cmd.equals("exit") || cmd.equals("type") 
            || cmd.equals("pwd") || cmd.equals("cd") || cmd.equals("jobs");
    }

    private static void executeBuiltIn(String mainCmd, ArrayList<String> parsedArgs, PrintStream outStream, PrintStream errStream, Path currentRegistryDir, String homePath) {
        if (mainCmd.equals("echo")) {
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
                if (isBuiltIn(targetCmd)) {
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
        } else if (mainCmd.equals("jobs")) {
            reapJobs(outStream, false);
        }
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

            if (arg.equals(">>") || arg.equals("1>>")) {
                if (i + 1 < parsedArgs.size()) {
                    config.stdoutFile = parsedArgs.get(i + 1);
                    config.appendStdout = true;
                    i++; 
                }
            }
            else if (arg.startsWith("1>>") && arg.length() > 3) {
                config.stdoutFile = arg.substring(3);
                config.appendStdout = true;
            }
            else if (arg.startsWith(">>") && arg.length() > 2) {
                config.stdoutFile = arg.substring(2);
                config.appendStdout = true;
            }
            else if (arg.equals("2>>")) {
                if (i + 1 < parsedArgs.size()) {
                    config.stderrFile = parsedArgs.get(i + 1);
                    config.appendStderr = true;
                    i++;
                }
            }
            else if (arg.startsWith("2>>") && arg.length() > 3) {
                config.stderrFile = arg.substring(3);
                config.appendStderr = true;
            }
            else if (arg.equals(">") || arg.equals("1>")) {
                if (i + 1 < parsedArgs.size()) {
                    config.stdoutFile = parsedArgs.get(i + 1);
                    config.appendStdout = false;
                    i++; 
                }
            }
            else if (arg.startsWith("1>") && arg.length() > 2) {
                config.stdoutFile = arg.substring(2);
                config.appendStdout = false;
            }
            else if (arg.startsWith(">") && arg.length() > 1) {
                config.stdoutFile = arg.substring(1);
                config.appendStdout = false;
            }
            else if (arg.equals("2>")) {
                if (i + 1 < parsedArgs.size()) {
                    config.stderrFile = parsedArgs.get(i + 1);
                    config.appendStderr = false;
                    i++;
                }
            }
            else if (arg.startsWith("2>") && arg.length() > 2) {
                config.stderrFile = arg.substring(2);
                config.appendStderr = false;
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
            reapJobs(System.out, true);

            System.out.print("$ ");
            System.out.flush();
            if (!sc.hasNextLine()) break;
            String cmd = sc.nextLine();

            ArrayList<String> rawArgs = parseArguments(cmd);
            if (rawArgs.isEmpty()) {
                continue;
            }

            RedirectionConfig redir = extractRedirection(rawArgs);
            ArrayList<String> parsedArgs = redir.cleanArgs;

            if (parsedArgs.isEmpty()) {
                continue;
            }

            boolean isBackground = false;
            if (parsedArgs.get(parsedArgs.size() - 1).equals("&")) {
                isBackground = true;
                parsedArgs.remove(parsedArgs.size() - 1);
            }

            if (parsedArgs.isEmpty()) {
                continue;
            }

            // Check if there are any pipeline symbols '|' in the sequence
            if (parsedArgs.contains("|")) {
                // Segment args into separate lists dynamically split by "|"
                List<ArrayList<String>> pipelineStages = new ArrayList<>();
                ArrayList<String> currentStage = new ArrayList<>();
                for (String token : parsedArgs) {
                    if (token.equals("|")) {
                        if (!currentStage.isEmpty()) {
                            pipelineStages.add(currentStage);
                            currentStage = new ArrayList<>();
                        }
                    } else {
                        currentStage.add(token);
                    }
                }
                if (!currentStage.isEmpty()) {
                    pipelineStages.add(currentStage);
                }

                boolean containsBuiltIn = false;
                for (ArrayList<String> stage : pipelineStages) {
                    if (isBuiltIn(stage.get(0))) {
                        containsBuiltIn = true;
                        break;
                    }
                }

                if (!containsBuiltIn) {
                    // Pure multi-stage process pipeline chain
                    List<ProcessBuilder> builders = new ArrayList<>();
                    for (int i = 0; i < pipelineStages.size(); i++) {
                        ProcessBuilder pb = new ProcessBuilder(pipelineStages.get(i));
                        pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                        
                        // Redirections for first and last boundaries
                        if (i == 0) {
                            if (isBackground) {
                                pb.redirectInput(new File("/dev/null"));
                            } else {
                                pb.redirectInput(ProcessBuilder.Redirect.INHERIT);
                            }
                        }
                        if (i == pipelineStages.size() - 1) {
                            if (redir.stdoutFile != null) {
                                Path outPath = currentRegistryDir.resolve(redir.stdoutFile).normalize();
                                pb.redirectOutput(redir.appendStdout ? ProcessBuilder.Redirect.appendTo(outPath.toFile()) : ProcessBuilder.Redirect.to(outPath.toFile()));
                            } else {
                                pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                            }
                        }
                        builders.add(pb);
                    }

                    List<Process> pipeline = ProcessBuilder.startPipeline(builders);

                    if (isBackground) {
                        int jobId = 1;
                        if (!activeJobs.isEmpty()) {
                            int maxId = 0;
                            for (Job job : activeJobs) {
                                if (job.id > maxId) maxId = job.id;
                            }
                            jobId = maxId + 1;
                        }
                        Process finalProcess = pipeline.get(pipeline.size() - 1);
                        System.out.println("[" + jobId + "] " + finalProcess.pid());
                        System.out.flush();
                        activeJobs.add(new Job(jobId, finalProcess.pid(), cmd.trim(), finalProcess));
                    } else {
                        for (Process p : pipeline) {
                            p.waitFor();
                        }
                    }
                } else {
                    // Hybrid dynamic stage routing using sequentially linked stream pipes
                    InputStream lastInputStream = isBackground ? new FileInputStream("/dev/null") : System.in;
                    PrintStream finalOutStream = System.out;
                    if (redir.stdoutFile != null) {
                        Path outPath = currentRegistryDir.resolve(redir.stdoutFile).normalize();
                        finalOutStream = new PrintStream(Files.newOutputStream(outPath, StandardOpenOption.CREATE, redir.appendStdout ? StandardOpenOption.APPEND : StandardOpenOption.TRUNCATE_EXISTING));
                    }

                    for (int i = 0; i < pipelineStages.size(); i++) {
                        ArrayList<String> stageArgs = pipelineStages.get(i);
                        String stageCmd = stageArgs.get(0);
                        boolean isLast = (i == pipelineStages.size() - 1);

                        if (isBuiltIn(stageCmd)) {
                            // Stage is a Built-in command
                            ByteArrayOutputStream outCapture = new ByteArrayOutputStream();
                            PrintStream stageOut = isLast ? finalOutStream : new PrintStream(outCapture);

                            InputStream originalIn = System.in;
                            try {
                                System.setIn(lastInputStream);
                                executeBuiltIn(stageCmd, stageArgs, stageOut, System.err, currentRegistryDir, homePath);
                            } finally {
                                System.setIn(originalIn);
                            }

                            if (!isLast) {
                                stageOut.flush();
                                lastInputStream = new ByteArrayInputStream(outCapture.toByteArray());
                            }
                        } else {
                            // Stage is an External process
                            ProcessBuilder pb = new ProcessBuilder(stageArgs);
                            pb.redirectError(ProcessBuilder.Redirect.INHERIT);

                            if (isLast) {
                                if (redir.stdoutFile != null) {
                                    Path outPath = currentRegistryDir.resolve(redir.stdoutFile).normalize();
                                    pb.redirectOutput(redir.appendStdout ? ProcessBuilder.Redirect.appendTo(outPath.toFile()) : ProcessBuilder.Redirect.to(outPath.toFile()));
                                } else {
                                    pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                                }
                            } else {
                                pb.redirectOutput(ProcessBuilder.Redirect.PIPE);
                            }

                            Process p = pb.start();
                            
                            // Stream data from last active pipe step directly into this subprocess
                            if (lastInputStream != System.in) {
                                final InputStream inSrc = lastInputStream;
                                final OutputStream outDest = p.getOutputStream();
                                Thread.ofVirtual().start(() -> {
                                    try (inSrc; outDest) {
                                        inSrc.transferTo(outDest);
                                    } catch (IOException ignored) {}
                                });
                            }

                            if (!isLast) {
                                lastInputStream = p.getInputStream();
                            } else {
                                p.waitFor();
                            }
                        }
                    }
                    if (redir.stdoutFile != null) {
                        finalOutStream.close();
                    }
                }
                continue;
            }

            String mainCmd = parsedArgs.get(0);

            PrintStream originalOut = System.out;
            PrintStream originalErr = System.err;
            PrintStream outStream = originalOut;
            PrintStream errStream = originalErr;

            if (redir.stdoutFile != null) {
                try {
                    Path outPath = currentRegistryDir.resolve(redir.stdoutFile).normalize();
                    if (outPath.getParent() != null) {
                        Files.createDirectories(outPath.getParent());
                    }
                    if (redir.appendStdout) {
                        outStream = new PrintStream(Files.newOutputStream(outPath, StandardOpenOption.CREATE, StandardOpenOption.APPEND));
                    } else {
                        outStream = new PrintStream(Files.newOutputStream(outPath));
                    }
                } catch (IOException e) {
                    System.err.println("Redirection failed: " + e.getMessage());
                    continue;
                }
            }

            if (redir.stderrFile != null) {
                try {
                    Path errPath = currentRegistryDir.resolve(redir.stderrFile).normalize();
                    if (errPath.getParent() != null) {
                        Files.createDirectories(errPath.getParent());
                    }
                    if (redir.appendStderr) {
                        errStream = new PrintStream(Files.newOutputStream(errPath, StandardOpenOption.CREATE, StandardOpenOption.APPEND));
                    } else {
                        errStream = new PrintStream(Files.newOutputStream(errPath));
                    }
                } catch (IOException e) {
                    System.err.println("Redirection failed: " + e.getMessage());
                    continue;
                }
            }

            if (mainCmd.equals("exit")) {
                if (outStream != originalOut) outStream.close();
                if (errStream != originalErr) errStream.close();
                break;
            } else if (mainCmd.equals("cd")) {
                if (parsedArgs.size() < 2 || parsedArgs.get(1).equals("~")) {
                    currentRegistryDir = Paths.get(homePath).toAbsolutePath();
                } else {
                    String targetPathStr = parsedArgs.get(1);
                    Path targetDir = currentRegistryDir.resolve(targetPathStr).normalize();
                    if (Files.notExists(targetDir)) {
                        errStream.println("cd: " + targetPathStr + ": No such file or directory");
                    } else {
                        currentRegistryDir = targetDir.toAbsolutePath();
                    }
                }
            } else if (isBuiltIn(mainCmd)) {
                executeBuiltIn(mainCmd, parsedArgs, outStream, errStream, currentRegistryDir, homePath);
            } else {
                String fullPath = getCommandPath(mainCmd);
                if (fullPath != null) {
                    try {
                        ProcessBuilder processBuilder = new ProcessBuilder(parsedArgs);
                        if (redir.stdoutFile != null) {
                            Path outPath = currentRegistryDir.resolve(redir.stdoutFile).normalize();
                            processBuilder.redirectOutput(redir.appendStdout ? ProcessBuilder.Redirect.appendTo(outPath.toFile()) : ProcessBuilder.Redirect.to(outPath.toFile()));
                        }
                        if (redir.stderrFile != null) {
                            Path errPath = currentRegistryDir.resolve(redir.stderrFile).normalize();
                            processBuilder.redirectError(redir.appendStderr ? ProcessBuilder.Redirect.appendTo(errPath.toFile()) : ProcessBuilder.Redirect.to(errPath.toFile()));
                        }

                        if (redir.stdoutFile == null && redir.stderrFile == null) {
                            if (isBackground) {
                                processBuilder.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                                processBuilder.redirectError(ProcessBuilder.Redirect.INHERIT);
                                processBuilder.redirectInput(new File("/dev/null"));
                            } else {
                                processBuilder.inheritIO();
                            }
                        } else {
                            if (redir.stdoutFile == null) processBuilder.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                            if (redir.stderrFile == null) processBuilder.redirectError(ProcessBuilder.Redirect.INHERIT);
                            if (isBackground) {
                                processBuilder.redirectInput(new File("/dev/null"));
                            } else {
                                processBuilder.redirectInput(ProcessBuilder.Redirect.INHERIT);
                            }
                        }

                        Process process = processBuilder.start();

                        if (isBackground) {
                            int jobId = 1;
                            if (!activeJobs.isEmpty()) {
                                int maxId = 0;
                                for (Job job : activeJobs) {
                                    if (job.id > maxId) maxId = job.id;
                                }
                                jobId = maxId + 1;
                            }
                            originalOut.println("[" + jobId + "] " + process.pid());
                            originalOut.flush();
                            activeJobs.add(new Job(jobId, process.pid(), cmd.trim(), process));
                        } else {
                            process.waitFor();
                        }
                    } catch (Exception e) {
                        errStream.println(mainCmd + ": execution failed");
                    }
                } else if (mainCmd.equals("cat")) {
                    StringBuilder allContent = new StringBuilder();
                    for (int i = 1; i < parsedArgs.size(); i++) {
                        Path filePath = currentRegistryDir.resolve(parsedArgs.get(i)).normalize();
                        if (Files.notExists(filePath)) {
                            errStream.println("cat: " + parsedArgs.get(i) + ": No such file or directory");
                        } else {
                            try {
                                String content = Files.readString(filePath);
                                allContent.append(content);
                            } catch (IOException e) {
                                errStream.println("An error occurred while reading the file: " + e.getMessage());
                            }
                        }
                    }
                    outStream.print(allContent.toString());
                } else {
                    errStream.println(mainCmd + ": not found");
                }
            }

            if (outStream != originalOut) outStream.close(); else outStream.flush();
            if (errStream != originalErr) errStream.close(); else errStream.flush();
        }
        sc.close();
    }
}