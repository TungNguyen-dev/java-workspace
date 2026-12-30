# java-jasper

JasperReports sample: `JasperReportApp` in `tungnn.tutor.java.jasper`, with its own `main`. It fills `employee_report.jrxml` from `HR.EMPLOYEES` and writes `storage/employee_report.pdf`.

## Arguments

```
--url <jdbc-url> --user <user> [--password <password>]
```

The password is asked on the terminal when `--password` is absent. A password given on the command line shows up in `ps` and in the shell history. `--schema` is not accepted because the report query names the `HR` schema. A usage error exits with code `2`.
