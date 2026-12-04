package com.revature.lms.assessment.coding;

/**
 * Compares a program's output with the expected output. Ignores what a learner can't see on screen -
 * Windows vs Linux line endings, spaces at the end of a line, blank lines at the end - and nothing else.
 */
public final class OutputComparator {

    private OutputComparator() {
    }

    public static boolean matches(String expected, String actual) {
        return actual != null && normalise(expected).equals(normalise(actual));
    }

    static String normalise(String text) {
        String[] lines = text.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
        StringBuilder out = new StringBuilder();
        for (String line : lines) {
            out.append(line.stripTrailing()).append('\n');
        }
        return out.toString().stripTrailing();
    }
}
