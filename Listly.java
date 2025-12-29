import java.util.Scanner;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Listly - A Terminal-based Music Player
 * Handles terminal UI and user commands.
 */
public class Listly {
    private static final Scanner scanner = new Scanner(System.in);
    
    // Use AtomicBoolean for thread-safe flag
    private static final AtomicBoolean processingCommand = new AtomicBoolean(false);
    
    // Use a single, consistent refresh mechanism
    private static Runnable createRefreshUI(Playlist playlist) {
        return () -> {
            // Only refresh if not currently processing a command
            if (!processingCommand.get()) {
                displayUI(playlist);
            }
        };
    }

    public static void main(String[] args) {
        Playlist playlist = new Playlist();
        playlist.loadPlaylist();

        System.out.println(Colors.colorize(Colors.GREEN, "Welcome to Listly Music Player!"));
        System.out.println("Type 'h' for help.");

        // Initial UI display
        displayUI(playlist);

        while (true) {
            try {
                String input = readInput();

                // Ensure thread-safe command processing
                processingCommand.set(true);
                
                // Create refresh runnable
                Runnable refresh = createRefreshUI(playlist);
                
                // Handle command
                handleCommand(playlist, input, refresh);
                
                // Reset processing flag
                processingCommand.set(false);
                
                // Minimal sleep to prevent tight looping
                sleep(1000);
            } catch (Exception e) {
                System.out.println(Colors.colorize(Colors.RED, "An error occurred: " + e.getMessage()));
                processingCommand.set(false);
                sleep(1000);
                displayUI(playlist);
            }
        }
    }

     /**
     * Handles all user command inputs with improved refresh mechanism.
     */
    private static void handleCommand(Playlist playlist, String input, Runnable refresh) {
        if (input.isEmpty()) {
            if (refresh != null) refresh.run();
            return;
        }

        String[] tokens = input.split("\\s+", 2);
        String command = tokens[0].toLowerCase();
        String arg = tokens.length > 1 ? tokens[1] : "";

        switch (command) {
            case "p" -> playlist.play(refresh);
            case "n" -> playlist.next(refresh);
            case "v" -> playlist.previous(refresh);
            case "l" -> {
                playlist.toggleLoop();
                if (refresh != null) refresh.run();
            }
            case "c" -> {
                playlist.clearPlaylist();
                if (refresh != null) refresh.run();
            }
            case "h" -> playlist.printHelp();
            case "e" -> exitApp(playlist);
            default -> parseExtendedCommand(playlist, command.charAt(0), arg, refresh);
        }
    }

    /**
     * Parses commands requiring additional arguments.
     */
    private static void parseExtendedCommand(Playlist playlist, char action, String arg, Runnable refresh) {
        switch (action) {
            case 'a' -> {
                if (!requireArgs(arg, "a <path1> <path2> ...")) return;
                playlist.addSong(arg);
                if (refresh != null) refresh.run();
            }
            case 'r' -> {
                if (!requireArgs(arg, "r <1> <2> ...")) return;
                playlist.removeSong(arg, refresh);
            }
            case 's' -> {
                if (!requireArgs(arg, "s <index>")) return;
                try {
                    int index = Integer.parseInt(arg) - 1;
                    if (playlist.isValidIndex(index)) {
                        playlist.setCurrentIndex(index);
                        playlist.play(refresh);
                    } else {
                        printWarn("Invalid index.");
                        if (refresh != null) refresh.run();
                    }
                } catch (NumberFormatException e) {
                    printWarn("Index must be a number.");
                    if (refresh != null) refresh.run();
                }
            }
            case 'm' -> {
                if (!requireArgs(arg, "m <from> <to>")) return;
                playlist.moveSongs(arg);
                if (refresh != null) refresh.run();
            }
            default -> {
                printWarn("Unknown command. Type 'h' for help.");
                if (refresh != null) refresh.run();
            }
        }
    }

    /**
     * Clears the screen and redraws the UI.
     */
    static void displayUI(Playlist playlist) {
        // Synchronize to prevent concurrent UI updates
        synchronized (Listly.class) {
            clearScreen();
            printHeader();
            playlist.printPlaylist();
            printOptions();
            System.out.print("> ");
            System.out.flush(); // Ensure prompt is immediately visible
        }
    }

    /**
     * Prints the UI header/banner.
     */
    private static void printHeader() {
        int Width = 100; 
        String TEXT = " Listly: Your Terminal Music Player ";
        String line = "─".repeat(Width);
        String padding = " ".repeat((Width - TEXT.length()) / 2); // Adjust padding for title
        String header = "│" + padding + Colors.colorize(Colors.BOLD_GREEN, TEXT) + padding + Colors.colorize(Colors.BOLD_BLACK, "│");

        System.out.println(Colors.colorize(Colors.BOLD_BLACK, "┌" + line + "┐"));
        System.out.println(Colors.colorize(Colors.BOLD_BLACK, header));
        System.out.println(Colors.colorize(Colors.BOLD_BLACK, "└" + line + "┘"));
    }


    /**
     * Displays available command options.
     */
    private static void printOptions() {
        System.out.println("\nCommands:" +
                Colors.colorize(Colors.GREEN, " (A)dd <paths>\t") +
                Colors.colorize(Colors.BOLD_RED, "(R)emove <indices>\t") +
                Colors.colorize(Colors.GREEN, "(P)lay/Pause\t") +
                Colors.colorize(Colors.ORANGE, "(N)ext\t\t\t") +
                Colors.colorize(Colors.ORANGE, "(V)prev"));
        System.out.println(Colors.colorize(Colors.PURPLE, "\t  (L)oop\t") +
                Colors.colorize(Colors.CYAN, "(S)eek <index>\t\t") +
                Colors.colorize(Colors.BOLD_BLACK, "(C)lear\t\t") +
                Colors.colorize(Colors.PURPLE, "(M)ove <from> <to>\t") +
                Colors.colorize(Colors.WHITE, "(H)elp\n\t") +
                Colors.colorize(Colors.RED, "  (E)xit"));
    }

    /**
     * Prints a formatted warning message.
     */
    private static void printWarn(String msg) {
        System.out.println(Colors.colorize(Colors.YELLOW, msg));
    }

    /**
     * Reads trimmed user input from the terminal.
     */
    private static String readInput() {
        return scanner.nextLine().trim();
    }

    /**
     * Safely exits the application.
     */
    private static void exitApp(Playlist playlist) {
        playlist.stopPlayback();
        playlist.savePlaylist();
        System.out.println(Colors.colorize(Colors.BLUE, "Exiting Listly. Thanks for listening!"));
        sleep(800);
        clearScreen();
        scanner.close();
        System.exit(0);
    }

    /**
     * Clears the terminal screen.
     */
    private static void clearScreen() {
        try {
            // ANSI escape code to clear the screen
            System.out.print("\033c");
            System.out.flush();
        } catch (Exception e) {
            // Fallback if clearing fails
            System.out.println("\n".repeat(20));
        }
    }


    /**
     * Sleeps the current thread for the given time.
     */
    private static void sleep(int ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {}
    }

    /**
     * Validates if an argument exists; prints usage otherwise.
     */
    private static boolean requireArgs(String arg, String usage) {
        if (arg.isEmpty()) {
            printWarn("Missing argument. Usage: " + usage);
            return false;
        }
        return true;
    }
}
