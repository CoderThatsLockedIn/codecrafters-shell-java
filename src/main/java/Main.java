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
                System.out.println();
                System.out.println(cmd.substring(5, cmd.length()));
            }
            System.out.println(cmd + ": command not found");
        }
        sc.close();
    }
}
