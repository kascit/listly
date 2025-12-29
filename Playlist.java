import javax.sound.sampled.*;
import javax.swing.SwingUtilities;

import java.io.File;
import java.io.IOException;
import java.nio.file.*;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Playlist class manages a collection of songs and handles playback operations.
 */
public class Playlist {
    private LinkedList songs;
    private LinkedList.Node currentNode;
    private boolean isLoopingPlaylist;
    private Clip currentClip;
    private AudioInputStream currentAudioStream;
    private boolean isPlaying;
    private static final String PLAYLIST_FILE = "playlist.dat";

    /**
     * Constructor: Initializes playlist with default values
     */
    public Playlist() {
        this.songs = new LinkedList();
        this.currentNode = null;
        this.isLoopingPlaylist = false;
        this.currentClip = null;
        this.currentAudioStream = null;
        this.isPlaying = false;
    }

    /**
     * Adds one or more songs to the playlist
     * 
     * @param paths The paths to the song files, can be quoted or separated by spaces/semicolons
     */
    public void addSong(String paths) {
        // Process quoted paths separately to avoid splitting them wrongly
        Pattern quotedPathPattern = Pattern.compile("\"([^\"]*)\"");  
        Matcher matcher = quotedPathPattern.matcher(paths);
        
        // Handle quoted paths
        while (matcher.find()) {
            String quotedPath = matcher.group(1).trim();
            if (!quotedPath.isEmpty()) {
                addSingleSong(quotedPath);
            }
        }
    
        // Handle unquoted paths (separated by spaces or semicolons)
        String unquotedPaths = matcher.replaceAll("");
        String[] potentialPaths = unquotedPaths.split("[;\\s]+");
    
        for (String potentialPath : potentialPaths) {
            potentialPath = potentialPath.trim();
            
            if (!potentialPath.isEmpty()) {
                // Handle absolute paths
                if (potentialPath.matches("^[a-zA-Z]:[\\\\/].*") || potentialPath.startsWith("/")) {
                    addSingleSong(potentialPath);
                } else {
                    // Resolve relative path to absolute
                    File file = new File(potentialPath);
                    String absolutePath = file.getAbsolutePath();
                    addSingleSong(absolutePath);
                }
            }
        }
    }
    
    /**
     * Helper method to add a single song by its file path
     * 
     * @param path The path to the song file
     */
    private void addSingleSong(String path) {
        // Convert backslashes to forward slashes for consistency
        path = path.replace("\\", "/");
    
        File file = new File(path);
        if (file.exists() && file.isFile()) {
            LinkedList.Node node = songs.add(new Song(path));
            //System.out.println(Colors.GREEN + "Added: " + file.getName() + Colors.RESET);
            if (currentNode == null && !songs.isEmpty()) {
                currentNode = node;  // Set the current song if playlist was empty
            }
        } else {
            System.out.println(Colors.YELLOW + "Invalid path: " + path + Colors.RESET);
        }
    }
    
    /**
     * Remove song(s) from the playlist by their index (1-based)
     * 
     * @param indices Space-separated indices of songs to remove
     */
    public void removeSong(String indices, Runnable refreshUI) {
        if (songs.isEmpty()) {
            System.out.println(Colors.YELLOW + "Playlist is empty." + Colors.RESET);
            return;
        }
        
        String[] indexArray = indices.trim().split("\\s+");
        
        // Convert to integers first
        int[] indexNumbers = new int[indexArray.length];
        int validCount = 0;
        
        for (String indexStr : indexArray) {
            try {
                int index = Integer.parseInt(indexStr) - 1; // Convert to 0-based
                if (index >= 0 && index < songs.size()) {
                    indexNumbers[validCount++] = index;
                } else {
                    System.out.println(Colors.YELLOW + "Invalid song number: " + (index + 1) + Colors.RESET);
                }
            } catch (NumberFormatException e) {
                System.out.println(Colors.YELLOW + "Invalid input: " + indexStr + ". Please use numbers." + Colors.RESET);
            }
        }
        
        // Sort indices in descending order to avoid shifting issues
        Arrays.sort(indexNumbers, 0, validCount);
        
        // Save playback state
        boolean wasPlaying = isPlaying;
        Song currentSong = currentNode != null ? currentNode.getData() : null;
        
        // If current song is playing, pause it before modifications
        if (wasPlaying) {
            pausePlayback();
        }
        
        // Remove in reverse order (highest index first)
        for (int i = validCount - 1; i >= 0; i--) {
            int indexToRemove = indexNumbers[i];
            try {
                // Save reference to the song being removed
                Song removedSong = songs.get(indexToRemove);
                
                // Check if it's the current song
                boolean isCurrentSong = (currentSong != null && currentSong.equals(removedSong));
                
                // Remove the song
                songs.remove(indexToRemove);
                //System.out.println(Colors.YELLOW + "Removed: " + removedSong.getName() + Colors.RESET);
                
                // If we're removing the current song, mark it for later handling
                if (isCurrentSong) {
                    currentSong = null;
                }
            } catch (IndexOutOfBoundsException e) {
                System.out.println(Colors.YELLOW + "Error removing song at index " + (indexToRemove + 1) + Colors.RESET);
            }
        }
        
        // Update the current node and playback state after all removals
        if (currentSong == null) {  // Current song was removed
            if (songs.isEmpty()) {
                currentNode = null;
                stopPlayback();
            } else {
                // Try to set to the next available song
                int newIndex = Math.min(indexNumbers[0], songs.size() - 1);
                currentNode = songs.getNodeAt(newIndex);
                
                // Resume playback if we were previously playing
                if (wasPlaying) {
                    playCurrentSong(refreshUI);
                }
            }
        } else {
            // Re-find the current node as its position might have changed
            int newIndex = 0;
            for (int i = 0; i < songs.size(); i++) {
                if (songs.get(i).equals(currentSong)) {
                    newIndex = i;
                    break;
                }
            }
            currentNode = songs.getNodeAt(newIndex);
            
            // Resume playback if we were previously playing
            if (wasPlaying) {
                playCurrentSong(refreshUI);
            }
        }
        
        // Update the UI after all changes
        if (refreshUI != null) {
            refreshUI.run();
        }
    }


    /**
     * Check if the given index is within the valid range of the playlist
     * 
     * @param idx Index to check
     * @return true if valid, false otherwise
     */
    public boolean isValidIndex(int idx) {
        return idx >= 0 && idx < songs.size();
    }

    /**
     * Set the current song index if valid
     * 
     * @param idx Index to set as current
     */
    public void setCurrentIndex(int idx) {
        if (isValidIndex(idx)) {
            currentNode = songs.getNodeAt(idx);
            //System.out.println(Colors.BLUE + "Current song set to: " + currentNode.getData().getName() + Colors.RESET);
        } else {
            System.out.println(Colors.YELLOW + "Invalid index. Cannot set current song." + Colors.RESET);
        }
    }

    

    /**
     * Print the current playlist with highlighting in an ASCII box
     */
    public void printPlaylist() {
        if (songs.isEmpty()) {
            System.out.println(Colors.YELLOW + "┌" + "─".repeat(100) + "┐");
            System.out.println("│                                           Playlist is empty.                                       │");
            System.out.println("└" + "─".repeat(100) + "┘" + Colors.RESET);
            return;
        }

        // Find the longest song name to determine box width
        int maxLength = 0;
        LinkedList.Node temp = songs.getHead();
        while (temp != null) {
            int nameLength = temp.getData().getName().length();
            if (nameLength > maxLength) {
                maxLength = nameLength;
            }
            temp = temp.getNext();
            if (songs.isCircular() && temp == songs.getHead()) break;
        }
        
        // Ensure minimum width and account for index numbers and status icons
        int boxWidth = Math.max(maxLength + 10, 100);
        
        // Print box top
        printBoxBorder(boxWidth, '┌', '┐');
        
        // Print header
        String rawHeader = "Current Playlist" + (isLoopingPlaylist ? " (Loop Enabled)" : "");
        int padding = (boxWidth - rawHeader.length()) / 2;

        System.out.print(Colors.BLUE + "│" + " ".repeat(padding));
        System.out.print(Colors.RESET + "Current Playlist");
        if (isLoopingPlaylist) System.out.print(Colors.YELLOW + " (Loop Enabled)");
        System.out.print(Colors.RESET + Colors.BLUE);
        System.out.println(" ".repeat(boxWidth - rawHeader.length() - padding) + "│" + Colors.RESET);

        // Print separator
        printBoxBorder(boxWidth, '├', '┤');
        
        // Print songs
        int index = 1;
        temp = songs.getHead();
        while (temp != null) {
            String indexStr = String.format("%2d", index);
            String songName = temp.getData().getName();
            
            String status = (temp == currentNode)
                    ? (isPlaying ? " ❚❚ " : " ▶ ")
                    : "  ";
            
            String line = status + indexStr + ". " + songName + " ";
            
            // Handle colored output with proper padding
            String colorPrefix = (temp == currentNode) 
                    ? Colors.BG_GREEN 
                    : "";
            String colorSuffix = (temp == currentNode) 
                    ? Colors.RESET 
                    : "";
            
            System.out.print(Colors.BLUE + "│  " + Colors.RESET);
            System.out.print(colorPrefix + line + colorSuffix);
            
            // Calculate padding considering color codes
            int visibleChars = line.length();
            int paddingNeeded = boxWidth - visibleChars - 2; // -2 for the "│ " at start and " │" at end
            
            System.out.println(" ".repeat(Math.max(0, paddingNeeded)) + Colors.BLUE + "│" + Colors.RESET);
            
            temp = temp.getNext();
            index++;
            if (songs.isCircular() && temp == songs.getHead()) break;
        }
        
        // Print box bottom
        printBoxBorder(boxWidth, '└', '┘');
    }

    /**
     * Helper method to print box borders
     * 
     * @param width Width of the box
     * @param leftChar Character for left corner
     * @param rightChar Character for right corner
     */
    private void printBoxBorder(int width, char leftChar, char rightChar) {
        System.out.print(Colors.BLUE + leftChar);
        System.out.print("─".repeat(width));
        System.out.println(rightChar + Colors.RESET);
    }
    
    /**
     * Clear the playlist
     */
    public void clearPlaylist() {
        stopPlayback();
        songs.clear();
        currentNode = null;
        System.out.println(Colors.YELLOW + "Playlist cleared." + Colors.RESET);
    }

    /**
     * Move songs within the playlist with proper handling of circular lists
     * 
     * @param indices Format: "fromIdx toIdx, fromIdx toIdx, ..."
     */
    public void moveSongs(String indices) {
        if (songs.isEmpty()) {
            System.out.println(Colors.YELLOW + "Playlist is empty." + Colors.RESET);
            return;
        }
        
        String[] pairs = indices.split("[,;]");
        
        // Temporarily make the list linear if it's circular
        boolean wasCircular = songs.isCircular();
        if (wasCircular) {
            songs.makeLinear();
        }

        for (String pair : pairs) {
            String[] parts = pair.trim().split("\\s+");
            if (parts.length != 2) {
                System.out.println(Colors.YELLOW + "Invalid format: " + pair + ". Use 'from to' format." + Colors.RESET);
                continue;
            }

            try {
                int from = Integer.parseInt(parts[0].trim()) - 1; // Convert to 0-based
                int to = Integer.parseInt(parts[1].trim()) - 1;

                if (from < 0 || from >= songs.size() || to < 0 || to >= songs.size()) {
                    System.out.println(Colors.YELLOW + "Invalid indices: " + pair + Colors.RESET);
                    continue;
                }

                if (from == to) {
                    System.out.println(Colors.YELLOW + "No change needed for: " + pair + Colors.RESET);
                    continue;
                }

                // Save a reference to the song we're moving
                Song movedSong = songs.get(from);
                
                // Save reference to current song if needed
                boolean wasCurrentSong = (currentNode != null && currentNode.getData().equals(movedSong));
                
                // Remove and re-add the song
                songs.remove(from);
                LinkedList.Node newNode = songs.addAt(to, movedSong);
                
                //System.out.println(Colors.GREEN + "Moved song from " + (from + 1) + " to " + (to + 1) + Colors.RESET);

                // Update currentNode if it was moved
                if (wasCurrentSong) {
                    currentNode = newNode;
                }

            } catch (NumberFormatException e) {
                System.out.println(Colors.YELLOW + "Invalid number in: " + pair + Colors.RESET);
            } catch (IndexOutOfBoundsException e) {
                System.out.println(Colors.YELLOW + "Index out of bounds: " + pair + Colors.RESET);
            }
        }
        
        // Restore circular status if it was circular before
        if (wasCircular && isLoopingPlaylist) {
            songs.makeCircular();
        }
    }

    /**
     * Get the songs linked list
     * 
     * @return The linked list of songs
     */
    public LinkedList getSongs() {
        return songs;
    }

    /**
     * Get the current index of the playing song
     * 
     * @return The current index, or -1 if no song is selected
     */
    public int getCurrentIndex() {
        if (songs.isEmpty() || currentNode == null) {
            return -1;
        }
        
        int index = 0;
        LinkedList.Node temp = songs.getHead();
        while (temp != null) {
            if (temp == currentNode) {
                return index;
            }
            temp = temp.getNext();
            index++;
            if (songs.isCircular() && temp == songs.getHead()) break;
        }
        return -1;
    }

    /**
     * Check if loop mode is enabled
     * 
     * @return true if loop mode is enabled, false otherwise
     */
    public boolean isLoopEnabled() {
        return isLoopingPlaylist;
    }

    /**
     * Set the loop mode
     * 
     * @param enabled true to enable loop mode, false to disable
     */
    public void setLoopEnabled(boolean enabled) {
        isLoopingPlaylist = enabled;
        if (enabled) {
            songs.makeCircular();
        } else {
            songs.makeLinear();
        }
    }
    
    /**
     * Print help information
     */
    public void printHelp() {
        System.out.println(Colors.BLUE + "\nAvailable Commands:" + Colors.RESET);
        System.out.println("  a <paths>        - Add song(s) to the playlist (quoted paths for spaces)");
        System.out.println("  r <indices>      - Remove songs by their numbers (space separated)");
        System.out.println("  p                - Play/Pause the current song");
        System.out.println("  n                - Play the next song");
        System.out.println("  v                - Play the previous song");
        System.out.println("  l                - Toggle playlist looping");
        System.out.println("  s <index>        - Set and play song at the specified index");
        System.out.println("  c                - Clear the entire playlist");
        System.out.println("  m <from> <to>    - Move song from one position to another");
        System.out.println("  h                - Show this help message");
        System.out.println("  e                - Exit the player");
        try {
            Thread.sleep(5000);
        } catch (InterruptedException ignored) {}
    }
    
    /**
     * Save the current playlist to a file
     * 
     * @return true if saved successfully, false otherwise
     */
    public boolean savePlaylist() {
        try {
            // Create a StringBuilder to build our file content
            StringBuilder content = new StringBuilder();
            
            // First line: current index
            content.append(getCurrentIndex()).append('\n');
            
            // Second line: loop status
            content.append(isLoopingPlaylist).append('\n');
            
            // Add song paths, one per line
            LinkedList.Node current = songs.getHead();
            if (current != null) {
                do {
                    content.append(current.getData().getPath()).append('\n');
                    current = current.getNext();
                } while (current != null && (current != songs.getHead() || !songs.isCircular()));
            }
            
            // Write content to file
            Files.write(Paths.get(PLAYLIST_FILE), content.toString().getBytes());
            //System.out.println(Colors.GREEN + "Playlist saved successfully." + Colors.RESET);
            return true;
        } catch (IOException e) {
            System.err.println(Colors.YELLOW + "Error saving playlist: " + e.getMessage() + Colors.RESET);
            return false;
        }
    }
    
    /**
     * Load playlist from a file
     * 
     * @return true if loaded successfully, false otherwise
     */
    public boolean loadPlaylist() {
        try {
            if (!Files.exists(Paths.get(PLAYLIST_FILE))) {
                //System.out.println(Colors.YELLOW + "No saved playlist found." + Colors.RESET);
                return false;
            }
            
            // Clear current playlist before loading
            clearPlaylist();
            
            // Read all lines from file
            java.util.List<String> lines = Files.readAllLines(Paths.get(PLAYLIST_FILE));
            
            if (lines.size() < 3) {
                System.out.println(Colors.YELLOW + "Invalid playlist file format." + Colors.RESET);
                return false;
            }
            
            // Parse current index
            int currentIndex = Integer.parseInt(lines.get(0));
            
            // Parse loop status
            boolean loopStatus = Boolean.parseBoolean(lines.get(1));
            
            // Add songs to playlist
            for (int i = 3; i < lines.size(); i++) {
                String filePath = lines.get(i);
                File file = new File(filePath);
                if (file.exists() && file.isFile()) {
                    songs.add(new Song(filePath));
                } else {
                    System.out.println(Colors.YELLOW + "File not found: " + filePath + Colors.RESET);
                }
            }
            
            // Set the current song based on saved index
            if (currentIndex >= 0 && currentIndex < songs.size()) {
                currentNode = songs.getNodeAt(currentIndex);
            } else if (!songs.isEmpty()) {
                currentNode = songs.getHead();
            }
            
            // Set loop modes
            setLoopEnabled(loopStatus);
            
            //System.out.println(Colors.GREEN + "Playlist loaded successfully." + Colors.RESET);
            return true;
        } catch (IOException e) {
            System.err.println(Colors.YELLOW + "Error loading playlist: " + e.getMessage() + Colors.RESET);
            return false;
        } catch (NumberFormatException e) {
            System.err.println(Colors.YELLOW + "Invalid playlist file format." + Colors.RESET);
            return false;
        }
    }

    /**
     * Play or pause the playlist with improved playback control
     * 
     * @param refreshUI Optional Runnable to refresh the UI after action
     */
    public void play(Runnable refreshUI) {
        if (songs.isEmpty()) {
            System.out.println(Colors.colorize(Colors.YELLOW, "Playlist is empty."));
            return;
        }
    
        if (!isPlaying) {
            // Initialize current node if not set
            if (currentNode == null) {
                currentNode = songs.getHead();
            }
            
            // Set playlist traversal mode
            updatePlaylistTraversalMode();
            
            // If we have a paused clip, resume it
            if (currentClip != null && !currentClip.isRunning()) {
                resumePlayback(refreshUI);
            } else {
                // Otherwise play the current song
                playCurrentSong(refreshUI);
            }
        } else {
            pausePlayback();
            if (refreshUI != null) refreshUI.run();
        }
    }

    /**
     * Toggle looping of the entire playlist with improved control
     */
    public void toggleLoop() {
        isLoopingPlaylist = !isLoopingPlaylist;
        updatePlaylistTraversalMode();
        
        System.out.println(Colors.colorize(Colors.BLUE, "Looping ") + 
            (isLoopingPlaylist ? 
                Colors.colorize(Colors.GREEN, "enabled") : 
                Colors.colorize(Colors.YELLOW, "disabled")));
    }

    /**
     * Update playlist traversal mode based on loop setting
     */
    private void updatePlaylistTraversalMode() {
        if (isLoopingPlaylist) {
            songs.makeCircular();
        } else {
            songs.makeLinear();
        }
    }

    

    /**
     * Pause the current playback with improved feedback
     */
    private void pausePlayback() {
        if (currentClip != null && currentClip.isRunning()) {
            currentClip.stop();
            isPlaying = false;
            //System.out.println(Colors.colorize(Colors.BLUE, "Playback paused."));
        }
    }

    /**
     * Resume the current playback with thread-safe UI refresh
     * 
     * @param refreshUI Optional Runnable to refresh the UI after action
     */
    public void resumePlayback(Runnable refreshUI) {
        if (currentClip != null && !currentClip.isRunning()) {
            // Ensure thread-safe UI update
            SwingUtilities.invokeLater(() -> {
                //System.out.println(Colors.colorize(Colors.GREEN, "Resuming playback."));
                isPlaying = true;
                currentClip.start();
                
                // Refresh UI if needed
                if (refreshUI != null) {
                    refreshUI.run();
                }
            });
        }
    }

    
    

    /**
     * Helper method to stop only the current song playback
     * without changing the isPlaying flag
     */
    private void stopCurrentPlayback() {
        if (currentClip != null) {
            currentClip.stop();
            currentClip.close();
            currentClip = null;
        }
    }

    /**
     * Next track navigation with improved null handling
     * 
     * @param refreshUI Optional Runnable to refresh the UI after action
     */
    public void next(Runnable refreshUI) {
        if (songs.isEmpty() || currentNode == null) {
            System.out.println(Colors.colorize(Colors.YELLOW, "No songs to play."));
            if (refreshUI != null) refreshUI.run();
            return;
        }
        
        // Save current playback state
        boolean wasPlaying = isPlaying;
        
        // Safely stop current playback
        safeStopCurrentPlayback();
        
        // Navigate to next track
        LinkedList.Node nextNode = currentNode.getNext();
        if (nextNode == null && isLoopingPlaylist) {
            nextNode = songs.getHead();
        }
        
        if (nextNode != null) {
            currentNode = nextNode;
            
            // Resume playback if previously playing
            if (wasPlaying) {
                playCurrentSong(refreshUI);
            } else if (refreshUI != null) {
                refreshUI.run();
            }
        } else {
            System.out.println(Colors.colorize(Colors.YELLOW, "End of playlist reached."));
            isPlaying = false;
            if (refreshUI != null) refreshUI.run();
        }
    }

    /**
     * Previous track navigation with improved null handling
     * 
     * @param refreshUI Optional Runnable to refresh the UI after action
     */
    public void previous(Runnable refreshUI) {
        if (songs.isEmpty() || currentNode == null) {
            System.out.println(Colors.colorize(Colors.YELLOW, "No songs to play."));
            if (refreshUI != null) refreshUI.run();
            return;
        }
        
        // Save current playback state
        boolean wasPlaying = isPlaying;
        
        // Safely stop current playback
        safeStopCurrentPlayback();
        
        // Navigate to previous track
        LinkedList.Node prevNode = currentNode.getPrev();
        if (prevNode == null && isLoopingPlaylist) {
            prevNode = songs.getTail();
        }
        
        if (prevNode != null) {
            currentNode = prevNode;
            
            // Resume playback if previously playing
            if (wasPlaying) {
                playCurrentSong(refreshUI);
            } else if (refreshUI != null) {
                refreshUI.run();
            }
        } else {
            System.out.println(Colors.colorize(Colors.YELLOW, "Beginning of playlist reached."));
            isPlaying = false;
            if (refreshUI != null) refreshUI.run();
        }
    }

    /**
     * Safely stop current playback with null checks
     */
    private void safeStopCurrentPlayback() {
        try {
            // Close current clip if it exists
            if (currentClip != null) {
                if (currentClip.isRunning()) {
                    currentClip.stop();
                }
                currentClip.close();
            }
            
            // Close audio stream if it exists
            if (currentAudioStream != null) {
                currentAudioStream.close();
            }
        } catch (Exception e) {
            System.err.println(Colors.colorize(Colors.YELLOW, 
                "Error during safe stop: " + e.getMessage()));
        } finally {
            // Always reset references
            currentClip = null;
            currentAudioStream = null;
            isPlaying = false;
        }
    }

    /**
     * Stop the current playback with improved error handling
     */
    public void stopPlayback() {
        safeStopCurrentPlayback();
        //System.out.println(Colors.colorize(Colors.BLUE, "Playback stopped."));
    }

    /**
     * Play the current song with enhanced error recovery
     * 
     * @param refreshUI Optional Runnable to refresh the UI after action
     */
    private void playCurrentSong(Runnable refreshUI) {
        // Validate current node and song
        if (currentNode == null || currentNode.getData() == null) {
            System.out.println(Colors.colorize(Colors.RED, "No valid song to play."));
            isPlaying = false;
            if (refreshUI != null) refreshUI.run();
            return;
        }
        
        Song song = currentNode.getData();
        
        try {
            // Prepare audio stream and clip
            File audioFile = new File(song.getPath());
            if (!audioFile.exists()) {
                throw new IOException("Audio file not found: " + song.getPath());
            }
            
            // Ensure previous resources are cleaned up
            safeStopCurrentPlayback();
            
            // Open new audio stream and clip
            currentAudioStream = AudioSystem.getAudioInputStream(audioFile);
            currentClip = AudioSystem.getClip();
            currentClip.open(currentAudioStream);
            
            // Add a line listener to handle playback completion
            currentClip.addLineListener(event -> {
                if (event.getType() == LineEvent.Type.STOP) {
                    // Automatically move to next track if not manually stopped
                    if (isPlaying) {
                        SwingUtilities.invokeLater(() -> {
                            next(refreshUI);
                        });
                    }
                }
            });
            
            // Start playback
            currentClip.start();
            isPlaying = true;
            
            // Optional UI refresh
            if (refreshUI != null) {
                SwingUtilities.invokeLater(refreshUI);
            }
            
            // Print currently playing song
            //System.out.println(Colors.colorize(Colors.GREEN, "Now playing: " + song.getName()));
        } catch (Exception e) {
            System.out.println(Colors.colorize(Colors.RED, "Error playing song: " + song.getName()));
            System.out.println(Colors.colorize(Colors.RED, "Error details: " + e.getMessage()));
            
            // Reset playing state
            isPlaying = false;
            
            // Attempt to move to next song if current song fails
            if (isLoopingPlaylist) {
                next(refreshUI);
            } else if (refreshUI != null) {
                refreshUI.run();
            }
        }
    }
    
}