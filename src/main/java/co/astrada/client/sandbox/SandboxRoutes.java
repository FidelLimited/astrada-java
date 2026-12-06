package co.astrada.client.sandbox;

/** Written by scripts/sandbox-routes.mjs from the sandbox-only API definition; do not edit. */
public final class SandboxRoutes {
    private SandboxRoutes() {}

    /**
     * The sandbox-only operations: method and path template, the literal text in lower case. A
     * {@code {name}} in a segment stands for one or more characters other than "/". In 3.3.0 and earlier
     * these were regular expressions; to test a path, call {@link #matches(String, String)} rather
     * than reading the entries.
     */
    public static final String[][] ROUTES = {
        {"DELETE", "/card-subscriptions/{subscriptionId}"}, // /card-subscriptions/{subscriptionId}
        {"DELETE", "/network-bulk-feeds/{networkBulkFeedId}"}, // /network-bulk-feeds/{networkBulkFeedId}
        {"POST", "/simulate/ingestion/amex-gl"}, // /simulate/ingestion/amex-gl
        {"POST", "/simulate/ingestion/smartdata"}, // /simulate/ingestion/smartdata
        {"POST", "/simulate/ingestion/vbds"}, // /simulate/ingestion/vbds
        {"POST", "/simulate/ingestion/vcf"}, // /simulate/ingestion/vcf
        {"POST", "/simulate/transaction/scenario"}, // /simulate/transaction/scenario
        {"POST", "/simulate/transactions/{transactionId}"}, // /simulate/transactions/{transactionId}
        {"POST", "/simulate/transactions"}, // /simulate/transactions
        {"DELETE", "/subaccounts/{subaccountId}"}, // /subaccounts/{subaccountId}
    };

    /** Whether {@code method} and {@code path} (decoded, in lower case) name one of {@link #ROUTES}. */
    public static boolean matches(String method, String path) {
        for (String[] route : ROUTES) {
            if (route[0].equals(method) && pathFits(route[1], path)) {
                return true;
            }
        }
        return false;
    }

    /** Whether {@code path} has as many segments as {@code template} and each one fits. */
    static boolean pathFits(String template, String path) {
        java.util.List<String> want = segments(template);
        java.util.List<String> got = segments(path);
        if (want.size() != got.size()) {
            return false;
        }
        for (int i = 0; i < want.size(); i++) {
            if (!segmentFits(want.get(i), got.get(i))) {
                return false;
            }
        }
        return true;
    }

    /** {@code path} cut at every "/", empty segments kept. */
    static java.util.List<String> segments(String path) {
        java.util.List<String> out = new java.util.ArrayList<>();
        int start = 0;
        for (int slash = path.indexOf('/'); slash >= 0; slash = path.indexOf('/', start)) {
            out.add(path.substring(start, slash));
            start = slash + 1;
        }
        out.add(path.substring(start));
        return out;
    }

    /**
     * Whether {@code segment} fits one template segment: its literal text in place, each
     * {@code {name}} one or more characters ({@code "{jobId}:cancel"} fits {@code "j1:cancel"}).
     */
    static boolean segmentFits(String template, String segment) {
        java.util.List<String> literals = new java.util.ArrayList<>();
        int from = 0;
        for (int open = template.indexOf('{'); open >= 0; open = template.indexOf('{', from)) {
            literals.add(template.substring(from, open));
            from = template.indexOf('}', open) + 1;
        }
        literals.add(template.substring(from));
        if (literals.size() == 1) {
            return template.equals(segment);
        }
        String first = literals.get(0);
        String last = literals.get(literals.size() - 1);
        if (segment.length() < first.length() + last.length() || !segment.startsWith(first)
                || !segment.endsWith(last)) {
            return false;
        }
        return fitsFrom(literals, 1, segment.substring(first.length(), segment.length() - last.length()));
    }

    /**
     * Whether {@code rest} is one or more characters, then literals[i], one or more characters, and
     * so on up to the last literal (already matched at the end). It backtracks over split points,
     * which stays small because templates come only from the spec (one or two parameters a segment).
     */
    private static boolean fitsFrom(java.util.List<String> literals, int i, String rest) {
        if (i == literals.size() - 1) {
            return !rest.isEmpty();
        }
        String literal = literals.get(i);
        for (int at = rest.indexOf(literal, 1); at >= 0 && at < rest.length(); at = rest.indexOf(literal, at + 1)) {
            if (fitsFrom(literals, i + 1, rest.substring(at + literal.length()))) {
                return true;
            }
        }
        return false;
    }
}
