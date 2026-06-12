import java.util.Scanner;

public class Main {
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
                if (cmd.substring(5).equals("echo")) {
                    System.out.println("echo is a shell builtin");
                }
                else if (cmd.substring(5).equals("exit")) {
                    System.out.println("exit is a shell builtin");
                }
                else if (cmd.substring(5).equals("type")) {
                    System.out.println("type is a shell builtin");
                }
                else {
                    System.out.println(cmd.substring(5) + ": not found");
                }
            }
            else {
                System.out.println(cmd + ": command not found");
            }
        }
        sc.close();
    }
}
