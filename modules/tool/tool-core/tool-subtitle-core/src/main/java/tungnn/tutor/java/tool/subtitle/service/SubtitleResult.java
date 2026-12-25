package tungnn.tutor.java.tool.subtitle.service;

import java.nio.file.Path;
import tungnn.tutor.java.tool.subtitle.core.Transcript;

public record SubtitleResult(
        Transcript transcript,
        Path srt,
        Path vtt,
        Path muxedVideo,
        Transcript translation,
        Path translatedSrt,
        Path translatedVtt) {

    public SubtitleResult(Transcript transcript, Path srt, Path vtt, Path muxedVideo) {
        this(transcript, srt, vtt, muxedVideo, null, null, null);
    }
}
