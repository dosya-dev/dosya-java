package dev.dosya.sdk.internal;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * A response body that fails when no byte arrives for {@code idleTimeoutMs} while a read
 * is waiting. The JDK client's timeout covers the response headers only, so without this a
 * download whose body stalls after the headers blocks its reader forever.
 *
 * <p>A watchdog closes the underlying stream, which wakes the blocked read; the read then
 * throws {@link BodyTimeoutException}. Time spent between reads (a slow consumer) does not
 * count.
 *
 * <p>Internal to the SDK; not part of the public API.
 *
 * @since 0.3.0
 */
public final class IdleTimeoutInputStream extends FilterInputStream {

    /** Thrown by a read that waited longer than the idle timeout for the next byte. */
    public static final class BodyTimeoutException extends IOException {
        private final long timeoutMs;

        BodyTimeoutException(long timeoutMs) {
            super("No data received for " + timeoutMs + "ms; the response body stalled");
            this.timeoutMs = timeoutMs;
        }

        public long getTimeoutMs() {
            return timeoutMs;
        }
    }

    private static final ScheduledExecutorService WATCHDOG = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "dosya-download-watchdog");
        t.setDaemon(true);
        return t;
    });

    private final long idleTimeoutMs;
    private final long checkEveryMs;
    private final Object lock = new Object();
    private int readers;
    private long waitingSince;
    private boolean timedOut;
    private boolean closed;
    private ScheduledFuture<?> check;

    private IdleTimeoutInputStream(InputStream in, long idleTimeoutMs) {
        super(in);
        this.idleTimeoutMs = idleTimeoutMs;
        this.checkEveryMs = Math.max(10, Math.min(1000, idleTimeoutMs / 4));
    }

    /** Wraps {@code in}; returns it unchanged when {@code idleTimeoutMs} is 0 or less. */
    public static InputStream wrap(InputStream in, long idleTimeoutMs) {
        if (in == null || idleTimeoutMs <= 0 || in instanceof IdleTimeoutInputStream) return in;
        return new IdleTimeoutInputStream(in, idleTimeoutMs);
    }

    @Override
    public int read() throws IOException {
        enter();
        try {
            return ended(super.read());
        } catch (IOException e) {
            throw translate(e);
        } finally {
            leave();
        }
    }

    @Override
    public int read(byte[] b, int off, int len) throws IOException {
        enter();
        try {
            return ended(super.read(b, off, len));
        } catch (IOException e) {
            throw translate(e);
        } finally {
            leave();
        }
    }

    @Override
    public long skip(long n) throws IOException {
        enter();
        try {
            return super.skip(n);
        } catch (IOException e) {
            throw translate(e);
        } finally {
            leave();
        }
    }

    @Override
    public void close() throws IOException {
        synchronized (lock) {
            closed = true;
            cancelCheck();
        }
        super.close();
    }

    private void enter() throws IOException {
        synchronized (lock) {
            if (timedOut) throw new BodyTimeoutException(idleTimeoutMs);
            if (readers++ == 0) waitingSince = System.nanoTime();
            if (check == null && !closed) {
                check = WATCHDOG.scheduleWithFixedDelay(this::inspect, checkEveryMs, checkEveryMs, TimeUnit.MILLISECONDS);
            }
        }
    }

    private void leave() {
        synchronized (lock) {
            readers--;
            // Each read that returns is progress (bytes, or the end of the stream).
            waitingSince = System.nanoTime();
        }
    }

    /** Stops the watchdog at the end of the stream; one task per stream, not per read. */
    private int ended(int result) {
        if (result == -1) {
            synchronized (lock) {
                cancelCheck();
                closed = true;
            }
        }
        return result;
    }

    private IOException translate(IOException e) {
        synchronized (lock) {
            return timedOut ? (IOException) new BodyTimeoutException(idleTimeoutMs).initCause(e) : e;
        }
    }

    private void inspect() {
        synchronized (lock) {
            if (readers == 0 || timedOut || closed) return;
            if (TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - waitingSince) < idleTimeoutMs) return;
            timedOut = true;
            cancelCheck();
        }
        try {
            // Wakes the blocked read with an IOException, which translate() reports as a timeout.
            in.close();
        } catch (IOException ignored) {
            // The read fails either way.
        }
    }

    private void cancelCheck() {
        if (check != null) {
            check.cancel(false);
            check = null;
        }
    }
}
