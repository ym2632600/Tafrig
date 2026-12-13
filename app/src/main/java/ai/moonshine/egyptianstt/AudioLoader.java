package ai.moonshine.egyptianstt;

import android.content.Context;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMetadataRetriever;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.ShortBuffer;

/** Turns a picked audio file, or a finished recording, into 16 kHz mono floats. */
final class AudioLoader {

    static final int TARGET_RATE = 16000;

    private AudioLoader() {
    }

    static final class Clip {
        final float[] samples;
        final String name;
        final int seconds;

        Clip(float[] samples, String name, int seconds) {
            this.samples = samples;
            this.name = name;
            this.seconds = seconds;
        }
    }

    static Clip load(Context context, Uri uri, String name) throws IOException {
        float[] mono;
        int sourceRate;
        MediaExtractor extractor = new MediaExtractor();
        try {
            extractor.setDataSource(context, uri, null);
            int track = -1;
            MediaFormat format = null;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat candidate = extractor.getTrackFormat(i);
                String mime = candidate.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) {
                    track = i;
                    format = candidate;
                    break;
                }
            }
            if (track < 0 || format == null) {
                throw new IOException("no audio track in this file");
            }
            extractor.selectTrack(track);
            sourceRate = format.containsKey(MediaFormat.KEY_SAMPLE_RATE)
                    ? format.getInteger(MediaFormat.KEY_SAMPLE_RATE) : TARGET_RATE;
            int channels = format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)
                    ? format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) : 1;
            boolean floatPcm = format.containsKey(MediaFormat.KEY_PCM_ENCODING)
                    && format.getInteger(MediaFormat.KEY_PCM_ENCODING) == MediaCodecInfo_EncodingPcmFloat();
            ByteArrayOutputStream pcm = decode(extractor, format);
            mono = toMono(pcm.toByteArray(), channels, floatPcm);
        } finally {
            extractor.release();
        }
        float[] resampled = resample(mono, sourceRate, TARGET_RATE);
        return new Clip(resampled, name, Math.round(resampled.length / (float) TARGET_RATE));
    }

    private static int MediaCodecInfo_EncodingPcmFloat() {
        return android.media.AudioFormat.ENCODING_PCM_FLOAT;
    }

    private static ByteArrayOutputStream decode(MediaExtractor extractor, MediaFormat format)
            throws IOException {
        MediaCodec codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        boolean inputDone = false;
        boolean outputDone = false;
        try {
            codec.configure(format, null, null, 0);
            codec.start();
            while (!outputDone) {
                if (!inputDone) {
                    int inIndex = codec.dequeueInputBuffer(10000);
                    if (inIndex >= 0) {
                        ByteBuffer buffer = codec.getInputBuffer(inIndex);
                        int size = buffer == null ? -1 : extractor.readSampleData(buffer, 0);
                        if (size < 0) {
                            codec.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputDone = true;
                        } else {
                            codec.queueInputBuffer(inIndex, 0, size, extractor.getSampleTime(), 0);
                            extractor.advance();
                        }
                    }
                }
                int outIndex = codec.dequeueOutputBuffer(info, 10000);
                if (outIndex >= 0) {
                    ByteBuffer buffer = codec.getOutputBuffer(outIndex);
                    if (buffer != null && info.size > 0) {
                        byte[] chunk = new byte[info.size];
                        buffer.position(info.offset);
                        buffer.get(chunk, 0, info.size);
                        out.write(chunk);
                    }
                    codec.releaseOutputBuffer(outIndex, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true;
                    }
                } else if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat changed = codec.getOutputFormat();
                    if (changed.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                        // handled by caller through the input format in practice
                    }
                }
            }
        } finally {
            try {
                codec.stop();
            } catch (RuntimeException ignored) {
            }
            codec.release();
        }
        return out;
    }

    private static float[] toMono(byte[] pcm, int channels, boolean floatPcm) {
        int frames;
        float[] mono;
        if (floatPcm) {
            FloatBufferShim shim = new FloatBufferShim(pcm);
            frames = shim.frames(channels);
            mono = new float[frames];
            for (int i = 0; i < frames; i++) {
                float sum = 0f;
                for (int c = 0; c < channels; c++) {
                    sum += shim.get(i * channels + c);
                }
                mono[i] = sum / channels;
            }
        } else {
            ShortBuffer shorts = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
            frames = shorts.capacity() / channels;
            mono = new float[frames];
            for (int i = 0; i < frames; i++) {
                float sum = 0f;
                for (int c = 0; c < channels; c++) {
                    sum += shorts.get(i * channels + c) / 32768f;
                }
                mono[i] = sum / channels;
            }
        }
        return mono;
    }

    private static final class FloatBufferShim {
        private final ByteBuffer buffer;

        FloatBufferShim(byte[] bytes) {
            buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        }

        int frames(int channels) {
            return buffer.capacity() / 4 / channels;
        }

        float get(int index) {
            return buffer.getFloat(index * 4);
        }
    }

    static float[] resample(float[] input, int from, int to) {
        if (from == to || input.length == 0) {
            return input;
        }
        int outLength = Math.max(1, Math.round(input.length * (float) to / from));
        float[] out = new float[outLength];
        double step = (double) from / to;
        for (int i = 0; i < outLength; i++) {
            double position = i * step;
            int left = (int) Math.floor(position);
            int right = Math.min(left + 1, input.length - 1);
            float fraction = (float) (position - left);
            out[i] = input[left] * (1f - fraction) + input[right] * fraction;
        }
        return out;
    }

    static int durationSeconds(Context context, Uri uri) {
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(context, uri);
            String ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            return ms == null ? 0 : Math.round(Integer.parseInt(ms) / 1000f);
        } catch (RuntimeException e) {
            return 0;
        } finally {
            try {
                retriever.release();
            } catch (Exception ignored) {
            }
        }
    }

    static void writeWav(File file, short[] samples, int rate) throws IOException {
        try (DataOutputStream out = new DataOutputStream(new FileOutputStream(file))) {
            int dataSize = samples.length * 2;
            out.writeBytes("RIFF");
            out.writeInt(Integer.reverseBytes(36 + dataSize));
            out.writeBytes("WAVEfmt ");
            out.writeInt(Integer.reverseBytes(16));
            out.writeShort(Short.reverseBytes((short) 1));
            out.writeShort(Short.reverseBytes((short) 1));
            out.writeInt(Integer.reverseBytes(rate));
            out.writeInt(Integer.reverseBytes(rate * 2));
            out.writeShort(Short.reverseBytes((short) 2));
            out.writeShort(Short.reverseBytes((short) 16));
            out.writeBytes("data");
            out.writeInt(Integer.reverseBytes(dataSize));
            for (short sample : samples) {
                out.writeShort(Short.reverseBytes(sample));
            }
        }
    }

    static float[] readWav(File file) throws IOException {
        try (RandomAccessFile raf = new RandomAccessFile(file, "r")) {
            FileChannel channel = raf.getChannel();
            ByteBuffer header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
            channel.read(header);
            header.position(40);
            int dataSize = header.getInt();
            ByteBuffer data = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN);
            channel.read(data, 44);
            ShortBuffer shorts = data.asShortBuffer();
            float[] out = new float[shorts.capacity()];
            for (int i = 0; i < out.length; i++) {
                out[i] = shorts.get(i) / 32768f;
            }
            return out;
        }
    }
}
