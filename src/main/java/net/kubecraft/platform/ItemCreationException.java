package net.kubecraft.platform;

/** Thrown when an item stack cannot be produced (platform missing the item, bad data, ...). */
public class ItemCreationException extends Exception {

    public ItemCreationException(String message) {
        super(message);
    }

    public ItemCreationException(String message, Throwable cause) {
        super(message, cause);
    }
}