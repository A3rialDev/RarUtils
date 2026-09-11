package net.rarsmp.rarutils.voicechat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public final class WavUtil {

    private static final int SAMPLE_RATE = 48_000;

    private WavUtil() {
    }

    public static byte[] toWav(short[] pcm) {
        if (pcm == null || pcm.length == 0) {
            return new byte[0];
        }
        return toWav(pcm, pcm.length);
    }

    /** Encode at most {@code maxSamples} PCM samples (for Discord upload size limits). */
    public static byte[] toWav(short[] pcm, int maxSamples) {
        if (pcm == null || pcm.length == 0) {
            return new byte[0];
        }
        int samples = Math.min(pcm.length, Math.max(0, maxSamples));
        if (samples == 0) {
            return new byte[0];
        }
        int dataSize = samples * 2;
        ByteArrayOutputStream out = new ByteArrayOutputStream(44 + dataSize);
        try {
            out.write("RIFF".getBytes());
            writeInt(out, 36 + dataSize);
            out.write("WAVE".getBytes());
            out.write("fmt ".getBytes());
            writeInt(out, 16);
            writeShort(out, (short) 1);
            writeShort(out, (short) 1);
            writeInt(out, SAMPLE_RATE);
            writeInt(out, SAMPLE_RATE * 2);
            writeShort(out, (short) 2);
            writeShort(out, (short) 16);
            out.write("data".getBytes());
            writeInt(out, dataSize);
            ByteBuffer buffer = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN);
            for (int i = 0; i < samples; i++) {
                buffer.putShort(pcm[i]);
            }
            out.write(buffer.array());
            return out.toByteArray();
        } catch (IOException ex) {
            return new byte[0];
        }
    }

    public static int sampleRate() {
        return SAMPLE_RATE;
    }

    public static int durationMs(short[] pcm) {
        if (pcm == null || pcm.length == 0) {
            return 0;
        }
        return (int) ((pcm.length / (double) SAMPLE_RATE) * 1000.0);
    }

    private static void writeInt(ByteArrayOutputStream out, int value) throws IOException {
        out.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value).array());
    }

    private static void writeShort(ByteArrayOutputStream out, short value) throws IOException {
        out.write(ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(value).array());
    }
}
