import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws Exception {
        Scanner sc = new Scanner(System.in);
        
        while (cmd != "exit") {
            System.out.print("$ ");
            String cmd = sc.nextLine();
            if (cmd == "exit") {
                System.out.println(cmd);
                break;
            }
            System.out.println(cmd + ": command not found");
        }
        sc.close();
    }
}
