package tungnn.tutor.java.tool.subtitle.service;

import java.nio.file.Path;
import tungnn.tutor.java.tool.subtitle.core.Transcript;

public record SubtitleResult(Transcript transcript, Path srt, Path vtt, Path muxedVideo) {}
