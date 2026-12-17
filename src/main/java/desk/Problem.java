package desk;

class Problem extends RuntimeException {
    final int status;
    final String field;

    Problem(int status, String message) {
        super(message);
        this.status = status;
        this.field = "";
    }

    Problem(String field, String message) {
        super(message);
        this.status = 400;
        this.field = field;
    }

    static int positive(String value) {
        try {
            int n = Integer.parseInt(value);
            if (n > 0) return n;
        } catch (NumberFormatException ignored) {}
        throw new Problem(400, "Expected a positive integer.");
    }
}
