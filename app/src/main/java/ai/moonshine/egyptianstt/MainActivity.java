package ai.moonshine.egyptianstt;

import android.Manifest;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.SharedPreferences;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import ai.moonshine.voice.Transcriber;
import ai.moonshine.voice.Transcript;

/** Local Egyptian Arabic transcription. The model ships inside the APK and never leaves the phone. */
public class MainActivity extends AppCompatActivity {

    private static final int ARCH_TINY_STREAMING = 2;
    private static final String MODEL_ASSET_DIR = "model";
    private static final String PREF_TTS_SERVER = "tts_server";
    private static final String TTS_MODEL = "egtts-egy";
    private static final String TTS_VOICE = "1";
    private static final String[] MODEL_FILES = {
            "frontend.model.ort", "frontend.weights.ort", "encoder.ort", "adapter.ort",
            "cross_kv.ort", "decoder_kv.ort", "tokenizer.bin", "streaming_config.json"
    };

    private final ExecutorService worker = Executors.newSingleThreadExecutor();

    private Transcriber transcriber;
    private TextView statusView;
    private TextView resultView;
    private View progress;
    private MaterialButton transcribeButton;
    private MaterialButton copyButton;
    private MaterialButton speakButton;
    private MaterialButton recordButton;
    private View actionsRow;
    private EditText ttsServerField;
    private SharedPreferences prefs;
    private MediaPlayer player;
    private TextToSpeech systemTts;
    private boolean systemTtsReady;
    private boolean systemTtsHasArabic;

    private Uri pickedUri;
    private String pickedName;
    private int pickedSeconds;

    private AudioRecord recorder;
    private File recordedFile;
    private Thread recordThread;
    private volatile boolean recording;

    private ActivityResultLauncher<String[]> pickAudio;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        statusView = findViewById(R.id.status);
        resultView = findViewById(R.id.result);
        progress = findViewById(R.id.progress);
        transcribeButton = findViewById(R.id.transcribeButton);
        copyButton = findViewById(R.id.copyButton);
        speakButton = findViewById(R.id.speakButton);
        recordButton = findViewById(R.id.recordButton);
        actionsRow = findViewById(R.id.actionsRow);
        ttsServerField = findViewById(R.id.ttsServer);

        prefs = getSharedPreferences("tafrig", MODE_PRIVATE);
        ttsServerField.setText(prefs.getString(PREF_TTS_SERVER, SpeechClient.DEFAULT_BASE));
        ttsServerField.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                prefs.edit().putString(PREF_TTS_SERVER, s.toString().trim()).apply();
            }
        });

        pickAudio = registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
            if (uri == null) {
                return;
            }
            pickedUri = uri;
            pickedName = displayName(uri);
            pickedSeconds = AudioLoader.durationSeconds(this, uri);
            statusView.setText(describe(pickedName, pickedSeconds));
            transcribeButton.setEnabled(transcriber != null);
        });

        findViewById(R.id.pickButton).setOnClickListener(v ->
                pickAudio.launch(new String[]{"audio/*"}));

        recordButton.setOnClickListener(v -> {
            if (recording) {
                stopRecording();
            } else {
                startRecording();
            }
        });

        transcribeButton.setOnClickListener(v -> transcribePicked());

        copyButton.setOnClickListener(v -> {
            ClipboardManager clipboard =
                    (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            clipboard.setPrimaryClip(ClipData.newPlainText("transcript", resultView.getText()));
            Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show();
        });

        speakButton.setOnClickListener(v -> speak());

        systemTts = new TextToSpeech(this, status -> {
            if (status != TextToSpeech.SUCCESS) {
                return;
            }
            int result = systemTts.setLanguage(new Locale("ar", "EG"));
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                result = systemTts.setLanguage(new Locale("ar"));
            }
            systemTtsHasArabic = result != TextToSpeech.LANG_MISSING_DATA
                    && result != TextToSpeech.LANG_NOT_SUPPORTED;
            systemTtsReady = true;
        });

        transcribeButton.setEnabled(false);
        statusView.setText(R.string.loading_model);
        worker.execute(this::loadModel);
    }

    private void loadModel() {
        try {
            File modelDir = new File(getFilesDir(), MODEL_ASSET_DIR);
            if (!modelDir.isDirectory() || !allFilesPresent(modelDir)) {
                copyModelFromAssets(modelDir);
            }
            Transcriber loaded = new Transcriber();
            loaded.loadFromFiles(modelDir.getAbsolutePath(), ARCH_TINY_STREAMING);
            transcriber = loaded;
            runOnUiThread(() -> {
                statusView.setText(R.string.ready);
                transcribeButton.setEnabled(pickedUri != null);
            });
        } catch (Throwable error) {
            runOnUiThread(() -> statusView.setText(
                    getString(R.string.model_failed, String.valueOf(error.getMessage()))));
        }
    }

    private boolean allFilesPresent(File dir) {
        for (String name : MODEL_FILES) {
            File file = new File(dir, name);
            if (!file.isFile() || file.length() == 0) {
                return false;
            }
        }
        return true;
    }

    private void copyModelFromAssets(File dir) throws IOException {
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("cannot create " + dir);
        }
        byte[] buffer = new byte[64 * 1024];
        for (String name : MODEL_FILES) {
            File target = new File(dir, name);
            if (target.isFile() && target.length() > 0) {
                continue;
            }
            try (InputStream in = getAssets().open(MODEL_ASSET_DIR + "/" + name);
                 OutputStream out = new FileOutputStream(target)) {
                int read;
                while ((read = in.read(buffer)) > 0) {
                    out.write(buffer, 0, read);
                }
            }
        }
    }

    private void transcribePicked() {
        if (transcriber == null) {
            return;
        }
        if (recordedFile != null && pickedUri == null) {
            transcribeRecorded();
            return;
        }
        if (pickedUri == null) {
            return;
        }
        Uri uri = pickedUri;
        String name = pickedName;
        setBusy(true);
        worker.execute(() -> {
            try {
                AudioLoader.Clip clip = AudioLoader.load(this, uri, name);
                runTranscription(clip.samples, clip.seconds);
            } catch (Throwable error) {
                fail(getString(R.string.transcribe_failed, String.valueOf(error.getMessage())));
            }
        });
    }

    private void transcribeRecorded() {
        File file = recordedFile;
        setBusy(true);
        worker.execute(() -> {
            try {
                float[] samples = AudioLoader.readWav(file);
                runTranscription(samples, Math.round(samples.length / 16000f));
            } catch (Throwable error) {
                fail(getString(R.string.transcribe_failed, String.valueOf(error.getMessage())));
            }
        });
    }

    private void runTranscription(float[] samples, int seconds) {
        long started = System.currentTimeMillis();
        Transcript transcript = transcriber.transcribeWithoutStreaming(samples, 16000);
        String text = transcript == null ? "" : transcript.text();
        long elapsed = System.currentTimeMillis() - started;
        if (text == null) {
            text = "";
        }
        text = text.trim();
        if (text.isEmpty()) {
            fail(getString(R.string.nothing_heard));
            return;
        }
        String finalText = text;
        runOnUiThread(() -> {
            resultView.setText(finalText);
            actionsRow.setVisibility(View.VISIBLE);
            statusView.setText(getString(R.string.done, seconds, elapsed / 1000f));
            setBusy(false);
        });
    }

    private void speak() {
        String text = resultView.getText().toString().trim();
        if (text.isEmpty()) {
            return;
        }
        String base = ttsServerField.getText().toString().trim();
        if (base.isEmpty()) {
            base = SpeechClient.DEFAULT_BASE;
        }
        final String address = base;
        speakButton.setEnabled(false);
        statusView.setText(R.string.speaking);
        worker.execute(() -> {
            try {
                byte[] audio = SpeechClient.speak(address, text, TTS_VOICE, TTS_MODEL);
                File file = new File(getCacheDir(), "speech.wav");
                try (FileOutputStream out = new FileOutputStream(file)) {
                    out.write(audio);
                }
                play(file);
            } catch (SpeechClient.NotRunning notRunning) {
                runOnUiThread(() -> speakWithSystemEngine(text, address));
            } catch (Throwable error) {
                runOnUiThread(() -> speakWithSystemEngine(text, address));
            }
        });
    }

    /** egtts did not answer: use the platform engine, and say which voice actually spoke. */
    private void speakWithSystemEngine(String text, String address) {
        if (!systemTtsReady) {
            speakButton.setEnabled(true);
            statusView.setText(R.string.tts_not_ready);
            return;
        }
        if (!systemTtsHasArabic) {
            speakButton.setEnabled(true);
            statusView.setText(R.string.tts_no_arabic);
            return;
        }
        systemTts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "tafrig");
        speakButton.setEnabled(true);
        statusView.setText(getString(R.string.speak_fallback, address));
    }

    private void play(File file) {
        runOnUiThread(() -> {
            try {
                if (player != null) {
                    player.release();
                }
                player = new MediaPlayer();
                player.setDataSource(file.getAbsolutePath());
                player.setOnCompletionListener(mp -> {
                    speakButton.setEnabled(true);
                    statusView.setText(R.string.done_speaking);
                });
                player.setOnErrorListener((mp, what, extra) -> {
                    speakButton.setEnabled(true);
                    statusView.setText(getString(R.string.speak_failed, "MediaPlayer " + what));
                    return true;
                });
                player.prepare();
                player.start();
                statusView.setText(R.string.speaking_playing);
            } catch (Throwable error) {
                speakButton.setEnabled(true);
                statusView.setText(getString(R.string.speak_failed,
                        String.valueOf(error.getMessage())));
            }
        });
    }

    private void fail(String message) {
        runOnUiThread(() -> {
            statusView.setText(message);
            setBusy(false);
        });
    }

    private void setBusy(boolean busy) {
        progress.setVisibility(busy ? View.VISIBLE : View.GONE);
        transcribeButton.setEnabled(!busy && transcriber != null);
        recordButton.setEnabled(!busy);
    }

    private void startRecording() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.RECORD_AUDIO}, 1);
            return;
        }
        try {
            recordedFile = new File(getCacheDir(), "recording.wav");
            int minBuffer = AudioRecord.getMinBufferSize(16000,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            recorder = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                    Math.max(minBuffer, 16000));
            recorder.startRecording();
            recording = true;
            recordButton.setText(R.string.stop_recording);
            statusView.setText(R.string.recording);
            recordThread = new Thread(() -> {
                List<Short> samples = new ArrayList<>();
                short[] chunk = new short[1600];
                while (recording) {
                    int read = recorder.read(chunk, 0, chunk.length);
                    if (read > 0) {
                        for (int i = 0; i < read; i++) {
                            samples.add(chunk[i]);
                        }
                    }
                }
                short[] all = new short[samples.size()];
                for (int i = 0; i < all.length; i++) {
                    all[i] = samples.get(i);
                }
                try {
                    AudioLoader.writeWav(recordedFile, all, 16000);
                } catch (IOException ignored) {
                }
            });
            recordThread.start();
        } catch (Throwable error) {
            statusView.setText(getString(R.string.transcribe_failed,
                    String.valueOf(error.getMessage())));
        }
    }

    private void stopRecording() {
        recording = false;
        recordButton.setText(R.string.record);
        if (recorder != null) {
            try {
                recorder.stop();
            } catch (RuntimeException ignored) {
            }
            recorder.release();
            recorder = null;
        }
        try {
            if (recordThread != null) {
                recordThread.join(3000);
            }
        } catch (InterruptedException ignored) {
        }
        pickedUri = null;
        pickedName = getString(R.string.recorded_clip);
        int seconds = 0;
        if (recordedFile != null && recordedFile.isFile()) {
            seconds = Math.round(recordedFile.length() / 32000f);
        }
        pickedSeconds = seconds;
        statusView.setText(describe(pickedName, seconds));
        transcribeButton.setEnabled(transcriber != null && recordedFile != null);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 1 && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startRecording();
        }
    }

    private String displayName(Uri uri) {
        try (android.database.Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) {
                    String name = cursor.getString(index);
                    if (name != null && !name.isEmpty()) {
                        return name;
                    }
                }
            }
        } catch (RuntimeException ignored) {
        }
        return getString(R.string.picked_clip);
    }

    private String describe(String name, int seconds) {
        if (seconds <= 0) {
            return name;
        }
        return String.format(Locale.getDefault(), "%s · %d:%02d", name, seconds / 60, seconds % 60);
    }

    @Override
    protected void onDestroy() {
        recording = false;
        if (recorder != null) {
            try {
                recorder.stop();
            } catch (RuntimeException ignored) {
            }
            recorder.release();
        }
        if (transcriber != null) {
            transcriber.close();
        }
        if (player != null) {
            player.release();
            player = null;
        }
        if (systemTts != null) {
            systemTts.shutdown();
            systemTts = null;
        }
        worker.shutdown();
        super.onDestroy();
    }
}
