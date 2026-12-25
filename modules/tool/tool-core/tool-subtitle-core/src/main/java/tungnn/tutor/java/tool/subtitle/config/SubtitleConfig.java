package tungnn.tutor.java.tool.subtitle.config;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import tungnn.tutor.java.tool.subtitle.core.engine.WhisperConfig;

public record SubtitleConfig(
        String ffmpegPath,
        String ffprobePath,
        String whisperCliPath,
        Path whisperModel,
        Integer whisperThreads,
        Duration timeout) {

    public static final String ENV_FFMPEG_PATH = "SUBTITLE_FFMPEG_PATH";
    public static final String ENV_FFPROBE_PATH = "SUBTITLE_FFPROBE_PATH";
    public static final String ENV_WHISPER_CLI_PATH = "SUBTITLE_WHISPER_CLI_PATH";
    public static final String ENV_WHISPER_MODEL = "SUBTITLE_WHISPER_MODEL";
    public static final String ENV_WHISPER_THREADS = "SUBTITLE_WHISPER_THREADS";
    public static final String ENV_TIMEOUT_MINUTES = "SUBTITLE_TIMEOUT_MINUTES";

    // prefix of the _PROVIDER, _MODEL, _EFFORT and _TEMPERATURE variables used for translation
    public static final String ENV_LLM_PREFIX = "SUBTITLE_LLM";

    private static final int DEFAULT_TIMEOUT_MINUTES = 60;

    public static SubtitleConfig fromEnv(Map<String, String> env) {
        return fromEnv(env, null);
    }

    public static SubtitleConfig fromEnv(Map<String, String> env, String modelOverride) {
        var model = modelOverride != null ? modelOverride : value(env, ENV_WHISPER_MODEL);
        if (model == null) {
            throw new IllegalArgumentException("Whisper model is required: pass --model or set " + ENV_WHISPER_MODEL);
        }
        var timeoutMinutes = positiveInt(env, ENV_TIMEOUT_MINUTES);
        return new SubtitleConfig(
                valueOrDefault(env, ENV_FFMPEG_PATH, "ffmpeg"),
                valueOrDefault(env, ENV_FFPROBE_PATH, "ffprobe"),
                valueOrDefault(env, ENV_WHISPER_CLI_PATH, "whisper-cli"),
                Path.of(model),
                positiveInt(env, ENV_WHISPER_THREADS),
                Duration.ofMinutes(timeoutMinutes == null ? DEFAULT_TIMEOUT_MINUTES : timeoutMinutes));
    }

    public WhisperConfig whisper() {
        return new WhisperConfig(whisperCliPath, whisperModel, whisperThreads, timeout);
    }

    private static String value(Map<String, String> env, String key) {
        var raw = env.get(key);
        return raw == null || raw.isBlank() ? null : raw.strip();
    }

    private static String valueOrDefault(Map<String, String> env, String key, String fallback) {
        var value = value(env, key);
        return value == null ? fallback : value;
    }

    private static Integer positiveInt(Map<String, String> env, String key) {
        var value = value(env, key);
        if (value == null) {
            return null;
        }
        try {
            var number = Integer.parseInt(value);
            if (number > 0) {
                return number;
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(key + " must be a positive integer: " + value, e);
        }
        throw new IllegalArgumentException(key + " must be a positive integer: " + value);
    }
}
