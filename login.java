import java.util.Scanner;

public class login {
    private static final String AUTH_USERNAME = "admin";
    private static final String AUTH_PASSWORD = "admin";

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);

        System.out.print("Username: ");
        String username = scanner.nextLine().trim();

        System.out.print("Password: ");
        String password = scanner.nextLine().trim();

        if (isAuthenticated(username, password)) {
            System.out.println("Login successful. Launching Listly...");
            Listly.main(new String[0]);
        } else {
            System.out.println("Authentication failed. Exiting...");
            System.exit(1);
        }

        scanner.close();
    }

    private static boolean isAuthenticated(String username, String password) {
        return AUTH_USERNAME.equals(username) && AUTH_PASSWORD.equals(password);
    }
}
