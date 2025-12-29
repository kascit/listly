import java.io.File;

/**
 * Song class represents an audio file in the playlist
 */
public class Song {
    private final String filePath;
    
    /**
     * Constructor for Song
     * 
     * @param filePath Path to the audio file
     * @throws IllegalArgumentException if file path is null or empty
     */
    public Song(String filePath) {
        if (filePath == null || filePath.trim().isEmpty()) {
            throw new IllegalArgumentException("File path cannot be null or empty.");
        }
        this.filePath = filePath.trim();
    }
    
    /**
     * Get the full file path
     * 
     * @return The file path
     */
    public String getPath() {
        return filePath;
    }
    
    /**
     * Get just the filename without path
     * 
     * @return The file name
     */
    public String getName() {
        return new File(filePath).getName();
    }
}