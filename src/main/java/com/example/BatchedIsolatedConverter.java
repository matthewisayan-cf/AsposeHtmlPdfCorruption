package com.example;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;

/**
 * Batched isolated converter that reuses a ClassLoader for N conversions before resetting.
 * 
 * Strategy:
 * - Creates an isolated ClassLoader
 * - Uses it for N conversions (e.g., 10)
 * - Disposes it and creates a fresh one
 * - Repeat
 * 
 * This is much faster than per-conversion isolation while still preventing corruption.
 */
public class BatchedIsolatedConverter {
    private static final Logger LOGGER = LoggerFactory.getLogger(BatchedIsolatedConverter.class);
    
    private final int batchSize;
    private int conversionsInCurrentBatch = 0;
    private int totalConversions = 0;
    
    // Current isolated environment
    private URLClassLoader currentLoader = null;
    private Object currentConverterInstance = null;
    private Method currentConvertMethod = null;

    /**
     * Creates a batched isolated converter.
     * 
     * @param batchSize Number of conversions to perform before creating a fresh ClassLoader
     */
    public BatchedIsolatedConverter(int batchSize) {
        this.batchSize = batchSize;
        LOGGER.info("Batched isolated converter initialized with batch size: {} conversions", batchSize);
    }

    /**
     * Converts HTML to PDF, automatically managing ClassLoader lifecycle.
     * Creates a fresh isolated ClassLoader every N conversions.
     */
    public ByteArrayOutputStream htmlToPdfOutputStream(String html) throws Exception {
        totalConversions++;
        conversionsInCurrentBatch++;
        
        // Time to create a fresh ClassLoader?
        boolean needsFreshLoader = (currentLoader == null || conversionsInCurrentBatch > batchSize);
        
        if (needsFreshLoader) {
            // Clean up old loader if exists
            if (currentLoader != null) {
                LOGGER.info("Batch complete ({} conversions). Disposing old ClassLoader and creating fresh one.", 
                        conversionsInCurrentBatch - 1);
                try {
                    currentLoader.close();
                } catch (Exception e) {
                    LOGGER.warn("Error closing old ClassLoader", e);
                }
            }
            
            // Create fresh isolated environment
            createFreshEnvironment();
            conversionsInCurrentBatch = 1;
        }
        
        try {
            // Use reflection to call the converter in the isolated classloader
            Object result = currentConvertMethod.invoke(currentConverterInstance, html);
            
            // Extract bytes from the result ByteArrayOutputStream
            Method toByteArrayMethod = result.getClass().getMethod("toByteArray");
            byte[] pdfBytes = (byte[]) toByteArrayMethod.invoke(result);
            
            LOGGER.debug("Conversion #{} in batch (total #{}): {} bytes", 
                    conversionsInCurrentBatch, totalConversions, pdfBytes.length);
            
            // Return bytes in our classloader's ByteArrayOutputStream
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            out.write(pdfBytes);
            return out;
            
        } catch (Exception ex) {
            LOGGER.error("Failed to convert HTML to PDF in batched isolated mode", ex);
            throw new Exception("Failed to convert HTML to PDF in batched isolated mode", ex);
        }
    }
    
    /**
     * Creates a fresh isolated ClassLoader and converter instance.
     */
    private void createFreshEnvironment() throws Exception {
        LOGGER.debug("Creating fresh isolated ClassLoader environment");
        
        // Get classpath URLs
        ClassLoader currentContextLoader = Thread.currentThread().getContextClassLoader();
        URL[] urls = null;
        
        if (currentContextLoader instanceof URLClassLoader) {
            urls = ((URLClassLoader) currentContextLoader).getURLs();
        } else {
            ClassLoader systemLoader = ClassLoader.getSystemClassLoader();
            if (systemLoader instanceof URLClassLoader) {
                urls = ((URLClassLoader) systemLoader).getURLs();
            } else {
                // Parse from java.class.path (for fat JARs)
                String classPath = System.getProperty("java.class.path");
                String[] paths = classPath.split(System.getProperty("path.separator"));
                urls = new URL[paths.length];
                for (int i = 0; i < paths.length; i++) {
                    urls[i] = new java.io.File(paths[i]).toURI().toURL();
                }
            }
        }
        
        // Create fresh URLClassLoader
        currentLoader = new URLClassLoader(urls, ClassLoader.getPlatformClassLoader());
        
        // Load converter class through isolated loader
        Class<?> converterClass = currentLoader.loadClass("com.example.HtmlToPdfConverter");
        
        // Create instance
        currentConverterInstance = converterClass.getDeclaredConstructor().newInstance();
        
        // Get method reference
        currentConvertMethod = converterClass.getMethod("htmlToPdfOutputStream", String.class);
        
        LOGGER.debug("Fresh isolated environment created");
    }
    
    /**
     * Cleanup method - should be called when done with all conversions.
     */
    public void close() {
        if (currentLoader != null) {
            try {
                currentLoader.close();
                LOGGER.info("Final cleanup: Closed isolated ClassLoader after {} total conversions", 
                        totalConversions);
            } catch (Exception e) {
                LOGGER.warn("Error closing final ClassLoader", e);
            }
            currentLoader = null;
            currentConverterInstance = null;
            currentConvertMethod = null;
        }
    }
    
    public int getTotalConversions() {
        return totalConversions;
    }
}

