package tungnn.tutor.java.jasper;

import java.io.InputStream;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import net.sf.jasperreports.engine.*;
import tungnn.tutor.java.foundation.jdbc.ConnectionArgsUtils;
import tungnn.tutor.java.foundation.jdbc.ConnectionConfig;
import tungnn.tutor.java.foundation.jdbc.ConnectionUtils;

public class JasperReportApp {

    private static final ClassLoader CLASS_LOADER = JasperReportApp.class.getClassLoader();

    private static final String USAGE = "Usage: " + ConnectionArgsUtils.USAGE;

    public static void main(String[] args) throws SQLException, JRException {
        ConnectionConfig config;
        try {
            config = parseArguments(args);
        } catch (IllegalArgumentException | IllegalStateException e) {
            System.err.println(e.getMessage());
            System.err.println(USAGE);
            System.exit(2);
            return;
        }

        // 1. Establish connection with database
        try (Connection conn = ConnectionUtils.open(config)) {
            exportReport(conn);
        }
    }

    private static ConnectionConfig parseArguments(String[] args) {
        // The report query names its schema, so another one cannot be honoured
        if (Arrays.asList(args).contains("--schema")) {
            throw new IllegalArgumentException("--schema is not supported: the report always reads HR.EMPLOYEES");
        }
        return ConnectionArgsUtils.parse(args);
    }

    private static void exportReport(Connection conn) throws JRException {
        // 2. Load JRXML report template from resources dir
        String templatePath = "jrxml/employee_report.jrxml";
        InputStream templateStream = CLASS_LOADER.getResourceAsStream(templatePath);
        if (templateStream == null) {
            throw new IllegalStateException("Report template not found: " + templatePath);
        }

        // 3. Compile JRXML into JasperReport
        JasperReport jasperReport = JasperCompileManager.compileReport(templateStream);

        // 4. Prepare report parameters (if any)
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("reportTitle", "Employee Report");
        parameters.put("createdBy", "JasperReportApp");

        // 5. Fill the report using JDBC connection
        JasperPrint jasperPrint = JasperFillManager.fillReport(jasperReport, parameters, conn);

        // 6. Export the filled report to PDF
        Path pdfPath = Path.of("storage", "employee_report.pdf");
        JasperExportManager.exportReportToPdfFile(jasperPrint, pdfPath.toString());
    }
}
