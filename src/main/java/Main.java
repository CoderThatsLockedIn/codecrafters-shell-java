import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws Exception {
        Scanner sc = new Scanner(System.in);
        String cmd = sc.nextLine();
        System.out.print("$" + cmd + ": command not found");
        sc.close();
    }
}
