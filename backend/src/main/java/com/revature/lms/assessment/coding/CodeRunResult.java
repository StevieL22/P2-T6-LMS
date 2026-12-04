package com.revature.lms.assessment.coding;

import java.util.List;

/**
 * The result of one run request.
 *
 * @param compiled     false = compile error, nothing was run
 * @param compileError the compiler's message (server paths removed), only when compiled is false
 * @param outputs      one per input, in order
 */
public record CodeRunResult(boolean compiled, String compileError, List<CaseOutput> outputs) {

    public static CodeRunResult compileFailure(String message) {
        return new CodeRunResult(false, message, List.of());
    }
}
