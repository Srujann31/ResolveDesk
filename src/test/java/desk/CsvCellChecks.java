package desk;

/** Check the exact text written for one CSV field without a database connection. */
public class CsvCellChecks {
    private static int checks;

    private static void check(String label, String input, String expected) {
        String actual = ReportDAO.cell(input);
        if (!expected.equals(actual)) {
            throw new AssertionError(label + " expected " + expected + " but got " + actual);
        }
        checks++;
    }

    public static void main(String[] args) {
        check("missing value", null, "\"\"");
        check("empty value", "", "\"\"");
        check("spaces", "   ", "\"   \"");
        check("ordinary punctuation", "A+B = C", "\"A+B = C\"");
        check("email", "help@example.com", "\"help@example.com\"");
        check("quoted multiline text", "Cable, \"blue\"\r\nNext", "\"Cable, \"\"blue\"\"\r\nNext\"");

        for (String prefix : new String[]{"=", "+", "-", "@", "＝", "＋", "－", "＠"}) {
            check("formula prefix " + prefix, prefix + "1", "\"'" + prefix + "1\"");
        }
        check("spaces before formula", "  =2+2", "\"'  =2+2\"");
        check("quotes in formula", "=\"abc\"", "\"'=\"\"abc\"\"\"");
        check("leading tab", "\ttext", "\"'\ttext\"");
        check("leading carriage return", "\rtext", "\"'\rtext\"");
        check("leading newline", "\ntext", "\"'\ntext\"");

        System.out.println(checks + " CSV cell checks passed");
    }
}
