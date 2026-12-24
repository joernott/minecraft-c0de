package de.joernott.c0de.core.runner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.joernott.c0de.core.library.Library;
import de.joernott.c0de.core.library.LibraryRegistry;
import de.joernott.c0de.core.library.NativeFunction;
import de.joernott.c0de.core.library.standard.JsonValues;
import de.joernott.c0de.core.library.standard.StandardLibraries;
import de.joernott.c0de.core.value.FloatValue;
import de.joernott.c0de.core.value.IntegerValue;
import de.joernott.c0de.core.value.StringValue;
import de.joernott.c0de.core.value.Value;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The program runner for the tests of the documentation and the tutorials (task 14.1). */
class ProgramRunnerTest {
    private static final String ADDER = """
            PROGRAM adder
            NOOP
            NOOP
            FUNCTION sum
                PARAMETER n INTEGER
                RESULT result INTEGER
            BEGIN
                IF n = 0 ;
                BEGIN
                    RETURN
                END IF
                CALL sum
                    PARAMETER n n - 1 ;
                    RESULT result result
                ASSIGN result result + n ;
            END FUNCTION
            """;

    private static ProgramRunner.Options options(String yaml) {
        return ProgramRunner.Options.of(JsonValues.parseYaml(yaml));
    }

    private static Map<String, Object> run(String program, String yaml) {
        return ProgramRunner.run(program, options(yaml), StandardLibraries.registry());
    }

    @Test
    void runsAFunctionWithItsParameters() {
        Map<String, Object> report = run(ADDER, "function: sum\nparameters:\n  n: 10\n");
        assertEquals(true, report.get("valid"));
        assertEquals(true, report.get("run"));
        assertEquals("FINISHED", report.get("state"));
        assertEquals(0, report.get("exit_code"));
        assertEquals(Map.of("result", 55L), report.get("results"));
        assertTrue(ProgramRunner.succeeded(report));
    }

    /** The vault of the options (task 16.8): secrets, the persistent vault and *** for sensitive values. */
    @Test
    void runsProgramsWithAVault() {
        String program = """
                PROGRAM keys
                NOOP
                INCLUDE c0de/security
                NOOP
                FUNCTION main
                    RESULT key STRING
                    RESULT token STRING
                BEGIN
                    SECRET apiKey STRING
                    ASSIGN key apiKey ;
                    CALL c0de/security/OPEN_VAULT
                        PARAMETER password "secret" ;
                    SECRET stored STRING
                    ASSIGN token stored ;
                    CALL WRITE
                        PARAMETER value stored ;
                END FUNCTION
                """;
        Map<String, Object> report = run(program, """
                vault:
                  secrets:
                    apiKey: {type: STRING, value: abc}
                  persistent:
                    password: secret
                    secrets:
                      stored: {type: STRING, value: xyz}
                """);
        assertEquals("FINISHED", report.get("state"), () -> "report: " + report);
        assertEquals(Map.of("key", "abc", "token", "xyz"), report.get("results"));
        assertEquals(List.of(Map.of("stored", "***")), report.get("written"));

        Map<String, Object> without = run(program, "");
        assertEquals("CRASHED", without.get("state"));
        assertEquals("VAULT_UNAVAILABLE", ((Map<?, ?>) without.get("error")).get("name"));
    }

    @Test
    void reportsTheProblemsOfInvalidPrograms() {
        Map<String, Object> report = run("PROGRAM broken\nNOOP\nNOOP\nFUNCTION main\nBEGIN\nEND IF\n", "");
        assertEquals(false, report.get("valid"));
        assertEquals(false, report.get("run"));
        assertFalse(((List<?>) report.get("problems")).isEmpty());
        assertFalse(ProgramRunner.succeeded(report));
    }

    @Test
    void reportsEveryProblemOnceSortedByLine() {
        String program = """
                PROGRAM broken
                NOOP
                NOOP
                FUNCTION twice
                    PARAMETER value INTEGER
                    RESULT value INTEGER
                BEGIN
                    ASSIGN value value + 1 ;
                    ASSIGN value value + 2 ;
                    ASSIGN value value + 3 ;
                END FUNCTION
                NOOP
                FUNCTION main
                BEGIN
                    VARIABLE a INTEGER
                    VARIABLE a FLOAT
                END FUNCTION
                """;
        Map<String, Object> report = run(program, "");
        List<?> problems = (List<?>) report.get("problems");
        List<Integer> lines = problems.stream()
                .map(problem -> (Integer) ((Map<?, ?>) problem).get("line"))
                .toList();
        assertEquals(lines.stream().distinct().sorted().toList(), lines, "once each, sorted: " + problems);
        assertEquals(problems, run(program, "").get("problems"), "the same every time");
    }

    @Test
    void reportsLinesWiderThanASheet() {
        // 26 blocks from x=6 on reach x=31; a sheet ends at x=28 (task 18.4)
        String program = """
                PROGRAM wide
                NOOP
                NOOP
                FUNCTION main
                    RESULT text STRING
                BEGIN
                    ASSIGN text "a" ⊕ "b" ⊕ "c" ⊕ "d" ⊕ "e" ⊕ "f" ⊕ "g" ⊕ "h" ⊕ "i" ⊕ "j" ⊕ "k" ⊕ "l" ;
                END FUNCTION
                """;
        Map<String, Object> report = run(program, "");
        assertEquals(false, report.get("valid"), "report: " + report);
        List<?> problems = (List<?>) report.get("problems");
        assertEquals(1, problems.size(), "problems: " + problems);
        Map<?, ?> problem = (Map<?, ?>) problems.get(0);
        assertEquals(6, problem.get("line"));
        assertEquals("SYNTAX_ERROR_PLACEMENT", problem.get("code"));
        assertTrue(String.valueOf(problem.get("message")).contains("x=28"), "message: " + problem.get("message"));

        String fits = program.replace(" ⊕ \"k\" ⊕ \"l\"", "");
        assertEquals(true, run(fits, "").get("valid"), "a line up to x=28 fits");
    }

    @Test
    void reportsCrashesWithTheError() {
        Map<String, Object> report = run("""
                PROGRAM errors
                NOOP
                NOOP
                FUNCTION main
                    RESULT result INTEGER
                BEGIN
                    ASSIGN result 1 / 0 ;
                END FUNCTION
                """, "");
        assertEquals("CRASHED", report.get("state"));
        assertEquals(15, report.get("exit_code"));
        @SuppressWarnings("unchecked")
        Map<String, Object> error = (Map<String, Object>) report.get("error");
        assertEquals("DIVISION_BY_ZERO", error.get("name"));
        assertEquals(6L, error.get("line"));
        assertFalse(ProgramRunner.succeeded(report));
    }

    /** The errors of libraries have the names of their INTEGER constants (task 22.1). */
    @Test
    void namesTheErrorsOfIncludedLibraries() {
        String program = """
                PROGRAM limits
                NOOP
                INCLUDE test/errors
                NOOP
                FUNCTION main
                BEGIN
                    CALL RAISE
                        PARAMETER code %d ;
                        PARAMETER message "too far" ;
                END FUNCTION
                """;
        LibraryRegistry libraries = StandardLibraries.registry();
        libraries.add(new Library() {
            @Override
            public String name() {
                return "test/errors";
            }

            @Override
            public Map<String, Value> constants() {
                Map<String, Value> constants = new LinkedHashMap<>();
                constants.put("RATIO", new FloatValue(1100));
                constants.put("TEST_LIMIT", new IntegerValue(1100));
                return constants;
            }

            @Override
            public Map<String, NativeFunction> functions() {
                return Map.of();
            }
        });
        Map<?, ?> named = (Map<?, ?>) ProgramRunner.run(program.formatted(1100), options(""), libraries)
                .get("error");
        assertEquals(1100L, named.get("code"));
        assertEquals("TEST_LIMIT", named.get("name"));
        assertEquals("too far", named.get("message"));

        Map<?, ?> unknown = (Map<?, ?>) ProgramRunner.run(program.formatted(1101), options(""), libraries)
                .get("error");
        assertEquals(1101L, unknown.get("code"));
        assertFalse(unknown.containsKey("name"), "no constant has the code");

        Map<?, ?> notIncluded = (Map<?, ?>) ProgramRunner.run(
                        program.formatted(1100).replace("INCLUDE test/errors", "NOOP"), options(""), libraries)
                .get("error");
        assertFalse(notIncluded.containsKey("name"), "the library isn't included");
    }

    @Test
    void printsOnTheScreenAndReadsInput() {
        Map<String, Object> report = run("""
                PROGRAM talk
                NOOP
                NOOP
                FUNCTION main
                BEGIN
                    VARIABLE name STRING
                    VARIABLE count INTEGER
                    CALL INPUT
                        PARAMETER variable name ;
                    CALL INPUT
                        PARAMETER variable count ;
                    CALL PRINT
                        PARAMETER value "Hello, " ⊕ name ;
                    CALL PRINT
                        PARAMETER value count * 2 ;
                    CALL WRITE
                        PARAMETER value count ;
                END FUNCTION
                """, "input: [Steve, 21]\n");
        assertEquals("FINISHED", report.get("state"));
        assertEquals(List.of("Hello, Steve", "42"), report.get("screen"));
        assertEquals(List.of(Map.of("count", 21L)), report.get("written"));
    }

    @Test
    void stopsProgramsThatWaitForInput() {
        Map<String, Object> report = run("""
                PROGRAM waiting
                NOOP
                NOOP
                FUNCTION main
                BEGIN
                    VARIABLE count INTEGER
                    CALL INPUT
                        PARAMETER variable count ;
                END FUNCTION
                """, "max_steps: 100\n");
        assertEquals("STOPPED", report.get("state"));
        assertTrue(String.valueOf(report.get("stopped")).contains("INPUT"));
        assertFalse(ProgramRunner.succeeded(report));
    }

    @Test
    void theClockAndTheRandomNumbersAreFixed() {
        String program = """
                PROGRAM fixed
                NOOP
                INCLUDE c0de/math
                INCLUDE c0de/time
                NOOP
                FUNCTION main
                    RESULT hour INTEGER
                    RESULT random FLOAT
                BEGIN
                    CALL c0de/time/HOUR
                        RESULT result hour
                    CALL c0de/math/RANDOM
                        RESULT result random
                END FUNCTION
                """;
        Map<String, Object> first = run(program, "time: 2026-11-11T08:30:00Z\nseed: 7\n");
        Map<String, Object> second = run(program, "time: 2026-11-11T08:30:00Z\nseed: 7\n");
        assertEquals(8L, ((Map<?, ?>) first.get("results")).get("hour"));
        assertEquals(first.get("results"), second.get("results"));
    }

    @Test
    void programsWithTheMinecraftLibraryRunUntilTheyCallIt() {
        String program = """
                PROGRAM chime
                NOOP
                INCLUDE c0de/minecraft
                NOOP
                FUNCTION ring
                BEGIN
                    CALL c0de/minecraft/SOUND
                        PARAMETER note 12 ;
                        PARAMETER instrument "bell" ;
                END FUNCTION
                NOOP
                FUNCTION above
                    PARAMETER position STRUCT c0de/minecraft/POSITION
                    RESULT result STRUCT c0de/minecraft/POSITION
                BEGIN
                    ASSIGN result position ;
                    ASSIGN result.y position.y + 1 ;
                END FUNCTION
                """;
        Map<String, Object> pure = run(program, "function: above\nparameters:\n  position: {x: 1, y: 64, z: 2}\n");
        assertEquals(true, pure.get("valid"), () -> "problems: " + pure.get("problems"));
        assertEquals("FINISHED", pure.get("state"));
        assertEquals(Map.of("result", Map.of("x", 1L, "y", 65L, "z", 2L, "dimension", "")), pure.get("results"));

        Map<String, Object> game = run(program, "function: ring\n");
        assertEquals(true, game.get("valid"));
        assertEquals("CRASHED", game.get("state"));
        Map<?, ?> error = (Map<?, ?>) game.get("error");
        assertEquals("INVALID_ARGUMENT", error.get("name"), () -> "error: " + error);
        assertTrue(String.valueOf(error.get("message")).contains("needs the game"), () -> "error: " + error);
    }

    @Test
    void theMinecraftLibraryChecksItsParameters() {
        Map<String, Object> report = run("""
                PROGRAM wrong
                NOOP
                INCLUDE c0de/minecraft
                NOOP
                FUNCTION main
                BEGIN
                    VARIABLE where STRUCT c0de/minecraft/POSITION
                    CALL c0de/minecraft/GET_LEVER
                        PARAMETER lever where ;
                END FUNCTION
                """, "");
        assertEquals(false, report.get("valid"), () -> "problems: " + report.get("problems"));
    }

    @Test
    void otherLibrariesAndConstantsCanBeAdded() {
        LibraryRegistry libraries =
                StandardLibraries.registry().addConstant("C0DE_TEST_VERSION", new StringValue("1.2.3"));
        Map<String, Object> report = ProgramRunner.run("""
                PROGRAM other
                NOOP
                NOOP
                FUNCTION main
                    RESULT version STRING
                BEGIN
                    ASSIGN version C0DE_TEST_VERSION ;
                END FUNCTION
                """, ProgramRunner.Options.DEFAULT, libraries);
        assertEquals(Map.of("version", "1.2.3"), report.get("results"));
    }

    @Test
    void parametersMustFitTheFunction() {
        Map<String, Object> wrongType = run(ADDER, "function: sum\nparameters:\n  n: ten\n");
        assertEquals(false, wrongType.get("valid"));
        Map<String, Object> missing = run(ADDER, "function: sum\n");
        assertEquals(false, missing.get("valid"));
        Map<String, Object> unknown = run(ADDER, "function: total\n");
        assertEquals(false, unknown.get("valid"));
        assertThrows(IllegalArgumentException.class, () -> options("colour: red\n"));
    }

    @Test
    void comparesReportsWithExpectedValues() {
        Map<String, Object> report = run(ADDER, "function: sum\nparameters:\n  n: 10\n");
        assertEquals(List.of(), ProgramRunner.compare(JsonValues.parseYaml("results:\n  result: 55\n"), report));
        assertEquals(
                1,
                ProgramRunner.compare(JsonValues.parseYaml("results:\n  result: 56\n"), report)
                        .size());
        assertEquals(
                1,
                ProgramRunner.compare(JsonValues.parseYaml("screen: [x]\n"), report)
                        .size());
    }

    @Test
    void theCommandLinePrintsTheReportAndChecksTheExpectedValues(@TempDir Path folder) throws IOException {
        Path program = Files.writeString(folder.resolve("adder.c0de"), ADDER, StandardCharsets.UTF_8);
        Path options = Files.writeString(folder.resolve("adder.options.yaml"), "function: sum\nparameters: {n: 4}\n");
        Path right = Files.writeString(folder.resolve("right.yaml"), "results: {result: 10}\n");
        Path wrong = Files.writeString(folder.resolve("wrong.yaml"), "results: {result: 11}\n");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        PrintStream stdout = new PrintStream(out, true, StandardCharsets.UTF_8);
        PrintStream stderr = new PrintStream(err, true, StandardCharsets.UTF_8);
        String[] base = {"--options", options.toString(), "--expected"};
        assertEquals(0, Main.run(concat(base, right.toString(), program.toString()), stdout, stderr));
        assertTrue(out.toString(StandardCharsets.UTF_8).contains("result: 10"));
        assertEquals(1, Main.run(concat(base, wrong.toString(), program.toString()), stdout, stderr));
        assertTrue(err.toString(StandardCharsets.UTF_8).contains("results.result"));
        assertEquals(2, Main.run(new String[0], stdout, stderr));
        assertEquals(2, Main.run(new String[] {folder.resolve("missing.c0de").toString()}, stdout, stderr));
    }

    @Test
    void theLayoutHasTheBlocksOfTheMod() {
        Map<String, Object> layout = ProgramRunner.layout("""
                PROGRAM chime
                NOOP
                INCLUDE c0de/minecraft
                NOOP
                STRUCT point
                BEGIN
                    x INTEGER
                END STRUCT
                NOOP
                FUNCTION ring
                BEGIN
                    CALL c0de/minecraft/BEEP
                    VARIABLE n INTEGER 1 + 2
                END FUNCTION
                """, StandardLibraries.registry(), java.time.ZoneOffset.UTC);
        assertEquals("chime", layout.get("program"));
        List<?> lines = (List<?>) layout.get("lines");
        assertEquals(14, lines.size());
        Map<?, ?> noop = (Map<?, ?>) lines.get(1);
        assertEquals("neutral", noop.get("state"));
        Map<?, ?> struct = (Map<?, ?>) lines.get(4);
        assertEquals("c0de:type_struct_block", ((Map<?, ?>) ((List<?>) struct.get("blocks")).get(0)).get("block"));
        Map<?, ?> call = (Map<?, ?>) lines.get(11);
        assertEquals("valid", call.get("state"));
        List<?> variable = (List<?>) ((Map<?, ?>) lines.get(12)).get("blocks");
        assertEquals(Map.of("x", 6, "block", "c0de:variable_block", "text", "VARIABLE"), variable.get(0));
        assertEquals(
                Map.of("x", 10, "block", "c0de:operator_block", "state", "operator=add", "text", "+"), variable.get(4));
        assertEquals("c0de:type_integer_block", ((Map<?, ?>) variable.get(2)).get("block"));
    }

    @Test
    void theBlockOfTypeIsTheLibraryTypeBlock() {
        Map<String, Object> layout = ProgramRunner.layout("""
                PROGRAM painter
                NOOP
                FUNCTION draw
                BEGIN
                    VARIABLE c TYPE some/library/CANVAS
                END FUNCTION
                """, StandardLibraries.registry(), java.time.ZoneOffset.UTC);
        List<?> variable = (List<?>) ((Map<?, ?>) ((List<?>) layout.get("lines")).get(4)).get("blocks");
        assertEquals("c0de:type_library_block", ((Map<?, ?>) variable.get(2)).get("block"));
    }

    private static String[] concat(String[] base, String... more) {
        String[] all = new String[base.length + more.length];
        System.arraycopy(base, 0, all, 0, base.length);
        System.arraycopy(more, 0, all, base.length, more.length);
        return all;
    }
}
