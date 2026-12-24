package tungnn.tutor.java.tool.subtitle.core.format;

import tungnn.tutor.java.tool.subtitle.core.Transcript;

public class VttWriter implements SubtitleWriter {

    @Override
    public String render(Transcript transcript) {
        var output = new StringBuilder("WEBVTT\n\n");
        for (var cue : transcript.cues()) {
            output.append(CueTextUtils.timestamp(cue.start(), '.'))
                    .append(" --> ")
                    .append(CueTextUtils.timestamp(cue.end(), '.'))
                    .append('\n')
                    .append(escape(CueTextUtils.withoutBlankLines(cue.text())))
                    .append("\n\n");
        }
        return output.toString();
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
