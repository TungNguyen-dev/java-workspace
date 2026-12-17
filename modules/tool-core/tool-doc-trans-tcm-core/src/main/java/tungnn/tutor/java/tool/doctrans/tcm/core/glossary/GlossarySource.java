package tungnn.tutor.java.tool.doctrans.tcm.core.glossary;

import java.io.IOException;
import tungnn.tutor.java.tool.doctrans.core.glossary.Glossary;

public interface GlossarySource {

    String describe();

    Glossary load() throws IOException;
}
