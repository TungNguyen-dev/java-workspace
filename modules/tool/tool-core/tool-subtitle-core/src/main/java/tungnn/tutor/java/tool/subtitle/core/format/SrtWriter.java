package tungnn.tutor.java.tool.subtitle.core.format;

import tungnn.tutor.java.tool.subtitle.core.Transcript;

public class SrtWriter implements SubtitleWriter {

    @Override
    public String render(Transcript transcript) {
        var output = new StringBuilder();
        var number = 1;
        for (var cue : transcript.cues()) {
            output.append(number++)
                    .append('\n')
                    .append(CueTextUtils.timestamp(cue.start(), ','))
                    .append(" --> ")
                    .append(CueTextUtils.timestamp(cue.end(), ','))
                    .append('\n')
                    .append(CueTextUtils.withoutBlankLines(cue.text()))
                    .append("\n\n");
        }
        return output.toString();
    }
}
