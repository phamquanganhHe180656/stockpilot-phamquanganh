package com.stockpilot.concurrent;

import com.stockpilot.io.ReportExporter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class AutoExportScheduler {
    private static final Logger logger = LoggerFactory.getLogger(AutoExportScheduler.class);
    private final ReportExporter reportExporter;
    private ScheduledExecutorService scheduler;
    private final long intervalSeconds;

    public AutoExportScheduler(ReportExporter reportExporter, long intervalSeconds) {
        this.reportExporter = reportExporter;
        this.intervalSeconds = intervalSeconds;
    }

    public synchronized void start() {
        if (scheduler != null && !scheduler.isShutdown()) {
            logger.warn("Auto-export scheduler is already running.");
            return;
        }

        logger.info("Starting background auto-export scheduler (interval: {}s)...", intervalSeconds);
        scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "auto-export-thread");
            thread.setDaemon(true); // Daemon thread so it doesn't block JVM exit
            return thread;
        });

        scheduler.scheduleAtFixedRate(() -> {
            try {
                logger.info("Background thread: Generating periodic sales report snapshot...");
                String path = reportExporter.exportSalesReport(null, null);
                logger.info("Background thread: Snapshot exported successfully to {}", path);
            } catch (Exception e) {
                logger.error("Background thread: Failed to auto-export sales report snapshot", e);
            }
        }, intervalSeconds, intervalSeconds, TimeUnit.SECONDS);

        // Register JVM Shutdown Hook for graceful termination on program exit
        Runtime.getRuntime().addShutdownHook(new Thread(this::stop, "auto-export-shutdown-hook"));
    }

    public synchronized void stop() {
        if (scheduler == null || scheduler.isShutdown()) {
            return;
        }

        logger.info("Shutting down background auto-export scheduler gracefully...");
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                logger.warn("Scheduler did not terminate within 5 seconds. Forcing shutdown...");
                scheduler.shutdownNow();
            }
            logger.info("Background auto-export scheduler stopped.");
        } catch (InterruptedException e) {
            logger.error("Scheduler stop interrupted", e);
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
