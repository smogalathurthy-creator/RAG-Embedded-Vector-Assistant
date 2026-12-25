package com.portfolio.rag.service;

import com.portfolio.rag.config.RagProperties;
import com.portfolio.rag.exception.InvalidFileException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

/**
 * Stores original uploads on a local / mounted volume (Azure App Service: {@code /home}, Docker: named volume).
 * File names are generated server side to prevent path traversal.
 */
@Slf4j
@Service
public class FileStorageService {

    private final Path root;

    /**
     * @param ragProperties RAG settings providing the storage path
     */
    public FileStorageService(RagProperties ragProperties) {
        this.root = Path.of(ragProperties.storage().path()).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException ex) {
            throw new UncheckedIOException("Cannot create storage directory " + root, ex);
        }
        log.info("Document storage directory: {}", root);
    }

    /**
     * Stored file reference.
     *
     * @param path     absolute stored path
     * @param checksum SHA-256 hex digest of the content
     */
    public record StoredFile(Path path, String checksum) { }

    /**
     * @param file      uploaded file
     * @param extension validated extension
     * @return stored file and checksum
     */
    public StoredFile store(MultipartFile file, String extension) {
        Path target = root.resolve(UUID.randomUUID() + "." + extension.toLowerCase(Locale.ROOT)).normalize();
        if (!target.startsWith(root)) {
            throw new InvalidFileException("Invalid file name");
        }
        try (InputStream in = file.getInputStream();
             DigestInputStream digestIn = new DigestInputStream(in, MessageDigest.getInstance("SHA-256"))) {
            Files.copy(digestIn, target, StandardCopyOption.REPLACE_EXISTING);
            String checksum = HexFormat.of().formatHex(digestIn.getMessageDigest().digest());
            return new StoredFile(target, checksum);
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to store uploaded file", ex);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 not available", ex);
        }
    }

    /**
     * Deletes a stored file if it is inside the storage root.
     *
     * @param filePath stored path
     */
    public void delete(String filePath) {
        if (filePath == null) {
            return;
        }
        Path path = Path.of(filePath).toAbsolutePath().normalize();
        if (!path.startsWith(root)) {
            log.warn("Refusing to delete file outside storage root");
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException ex) {
            log.warn("Could not delete stored file {}", path.getFileName(), ex);
        }
    }
}
