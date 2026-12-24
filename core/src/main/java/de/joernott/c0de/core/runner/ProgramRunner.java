package de.joernott.c0de.core.runner;

import de.joernott.c0de.core.cursor.Cursor;
import de.joernott.c0de.core.cursor.CursorSettings;
import de.joernott.c0de.core.cursor.CursorState;
import de.joernott.c0de.core.error.C0deException;
import de.joernott.c0de.core.error.ErrorCode;
import de.joernott.c0de.core.eval.Declarations;
import de.joernott.c0de.core.eval.TypeRegistry;
import de.joernott.c0de.core.io.Console;
import de.joernott.c0de.core.io.TextScreen;
import de.joernott.c0de.core.library.LibraryProvider;
import de.joernott.c0de.core.library.LibraryRegistry;
import de.joernott.c0de.core.library.MemoryVault;
import de.joernott.c0de.core.library.SecretText;
import de.joernott.c0de.core.library.Vault;
import de.joernott.c0de.core.library.minecraft.MinecraftLibraryDefinition;
import de.joernott.c0de.core.library.standard.JsonValues;
import de.joernott.c0de.core.library.standard.StandardLibraries;
import de.joernott.c0de.core.line.Block;
import de.joernott.c0de.core.line.Keyword;
import de.joernott.c0de.core.line.Line;
import de.joernott.c0de.core.line.Notation;
import de.joernott.c0de.core.line.Sheet;
import de.joernott.c0de.core.program.Program;
import de.joernott.c0de.core.program.ProgramParser;
import de.joernott.c0de.core.program.Statement;
import de.joernott.c0de.core.sheet.SheetGeometry;
import de.joernott.c0de.core.validation.Problem;
import de.joernott.c0de.core.validation.Validation;
import de.joernott.c0de.core.validation.Validator;
import de.joernott.c0de.core.value.DebugText;
import de.joernott.c0de.core.value.IntegerValue;
import de.joernott.c0de.core.value.StructValue;
import de.joernott.c0de.core.value.Type;
import de.joernott.c0de.core.value.Value;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.ServiceLoader;

/**
 * Runs programs in the text notation of the guide outside of Minecraft, for the tests of the documentation and of
 * the tutorials of c0de.at (task 14.1): it validates the program, runs one function with the parameters of the
 * options, and reports the problems, the results, the error and what the program printed, as a tree that the
 * command line writes as YAML.
 *
 * <p>The library c0de/minecraft needs the game: the runner knows its types and functions (task 15.3), so programs
 * that include it are validated completely and run until they call one of its functions, which raises
 * INVALID_ARGUMENT. The libraries of other mods are added by {@link LibraryProvider}s on the class path.
 */
public final class ProgramRunner {
    private ProgramRunner() {}

    /**
     * How a program is run.
     *
     * @param function the entry function
     * @param parameters the values of its parameters by name, as YAML trees
     * @param input the values for INPUT, in the order the program asks for them
     * @param keys the keys for INKEY, one character each
     * @param seed the seed of the random number generator
     * @param time the time of the clock, which stands still
     * @param zone the time zone
     * @param columns the width of the screen
     * @param rows the height of the screen
     * @param maxSteps the number of steps after which the program is stopped
     * @param vault the vault of the process as YAML tree (docs/concept/20-lib-security.md), or null for none
     */
    public record Options(
            String function,
            Map<String, Object> parameters,
            List<Object> input,
            String keys,
            long seed,
            Instant time,
            ZoneId zone,
            int columns,
            int rows,
            int maxSteps,
            Object vault) {
        public static final Options DEFAULT = new Options(
                "main",
                Map.of(),
                List.of(),
                "",
                0,
                Instant.parse("2026-01-01T12:00:00Z"),
                ZoneId.of("UTC"),
                48,
                20,
                1_000_000,
                null);

        public Options {
            parameters = Map.copyOf(parameters);
            input = List.copyOf(input);
        }

        /**
         * Reads the options from a YAML tree; missing keys keep their default values.
         *
         * @throws IllegalArgumentException for unknown keys or values of the wrong kind
         */
        public static Options of(Object tree) {
            if (tree == null) {
                return DEFAULT;
            }
            if (!(tree instanceof Map<?, ?> map)) {
                throw new IllegalArgumentException("The options must be a map");
            }
            Options o = DEFAULT;
            String function = o.function;
            Map<String, Object> parameters = o.parameters;
            List<Object> input = o.input;
            String keys = o.keys;
            long seed = o.seed;
            Instant time = o.time;
            ZoneId zone = o.zone;
            int columns = o.columns;
            int rows = o.rows;
            int maxSteps = o.maxSteps;
            Object vault = o.vault;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                Object value = entry.getValue();
                switch (String.valueOf(entry.getKey())) {
                    case "function" -> function = String.valueOf(value);
                    case "parameters" -> parameters = stringMap(value, "parameters");
                    case "input" -> input = value instanceof List<?> list ? new ArrayList<>(list) : List.of(value);
                    case "keys" -> keys = String.valueOf(value);
                    case "seed" -> seed = number(value, "seed");
                    case "time" -> time = Instant.parse(String.valueOf(value));
                    case "zone" -> zone = ZoneId.of(String.valueOf(value));
                    case "columns" -> columns = (int) number(value, "columns");
                    case "rows" -> rows = (int) number(value, "rows");
                    case "max_steps" -> maxSteps = (int) number(value, "max_steps");
                    case "vault" -> {
                        vault = value;
                        vault(value);
                    }
                    default -> throw new IllegalArgumentException("Unknown option: " + entry.getKey());
                }
            }
            return new Options(function, parameters, input, keys, seed, time, zone, columns, rows, maxSteps, vault);
        }

        /**
         * A new vault from the option {@code vault}: {@code secrets} by name with {@code type} and {@code value},
         * and {@code persistent} with {@code password}, {@code open} and its {@code secrets}. Null without the
         * option.
         *
         * @throws IllegalArgumentException for unknown keys or values that don't fit
         */
        public static MemoryVault vault(Object tree) {
            if (tree == null) {
                return null;
            }
            Map<String, Object> options = stringMap(tree, "vault");
            MemoryVault vault = new MemoryVault();
            for (Map.Entry<String, Object> option : options.entrySet()) {
                switch (option.getKey()) {
                    case "secrets" -> secrets(option.getValue(), false).forEach(vault::withSecret);
                    case "persistent" -> {
                        Map<String, Object> persistent = stringMap(option.getValue(), "vault.persistent");
                        String password = "";
                        boolean open = false;
                        List<Vault.Secret> stored = List.of();
                        for (Map.Entry<String, Object> entry : persistent.entrySet()) {
                            switch (entry.getKey()) {
                                case "password" -> password = String.valueOf(entry.getValue());
                                case "open" -> open = Boolean.TRUE.equals(entry.getValue());
                                case "secrets" -> stored = secrets(entry.getValue(), true);
                                default ->
                                    throw new IllegalArgumentException(
                                            "Unknown option: vault.persistent." + entry.getKey());
                            }
                        }
                        if (password.isEmpty()) {
                            throw new IllegalArgumentException("The persistent vault needs a password");
                        }
                        vault.withPersistent(password, open, stored);
                    }
                    default -> throw new IllegalArgumentException("Unknown option: vault." + option.getKey());
                }
            }
            return vault;
        }

        private static List<Vault.Secret> secrets(Object tree, boolean persistent) {
            List<Vault.Secret> secrets = new ArrayList<>();
            stringMap(tree, "vault.secrets").forEach((name, secret) -> {
                Map<String, Object> properties = stringMap(secret, "vault.secrets." + name);
                Object value = properties.get("value");
                Value parsed = SecretText.parse(
                        String.valueOf(properties.getOrDefault("type", "STRING")),
                        value == null ? "" : String.valueOf(value));
                secrets.add(new Vault.Secret(name, parsed, persistent));
            });
            return secrets;
        }

        private static Map<String, Object> stringMap(Object value, String name) {
            if (!(value instanceof Map<?, ?> map)) {
                throw new IllegalArgumentException("The option " + name + " must be a map");
            }
            Map<String, Object> result = new LinkedHashMap<>();
            map.forEach((key, element) -> result.put(String.valueOf(key), element));
            return result;
        }

        private static long number(Object value, String name) {
            if (!(value instanceof Number number)) {
                throw new IllegalArgumentException("The option " + name + " must be a number");
            }
            return number.longValue();
        }
    }

    /** The standard libraries and the libraries of the providers on the class path. */
    public static LibraryRegistry libraries() {
        LibraryRegistry libraries = StandardLibraries.registry();
        ServiceLoader.load(LibraryProvider.class).forEach(provider -> provider.register(libraries));
        return withMinecraft(libraries);
    }

    /**
     * Validates and runs a program.
     *
     * @param text the program in the text notation of the guide
     * @return the report: program, function, valid, problems, run (false if the program was only validated),
     *     state, exit_code, results, error, screen, written
     */
    public static Map<String, Object> run(String text, Options options, LibraryRegistry libraries) {
        Map<String, Object> report = new LinkedHashMap<>();
        Sheet sheet = Notation.parse(text, options.zone());
        Program program = ProgramParser.parse(sheet);
        report.put("program", program.name());
        report.put("function", options.function());
        List<Map<String, Object>> problems = new ArrayList<>();
        Validation validation = Validator.validate(sheet, withMinecraft(libraries));
        List<Problem> found = new ArrayList<>(problems(validation));
        found.addAll(tooWide(sheet));
        found.sort(Comparator.comparingInt(Problem::line));
        for (Problem problem : found) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("line", problem.line());
            entry.put("code", problem.code().name());
            entry.put("message", problem.message());
            problems.add(entry);
        }
        report.put("valid", problems.isEmpty());
        report.put("problems", problems);
        if (!problems.isEmpty()) {
            report.put("run", false);
            return report;
        }
        Optional<Statement.FunctionDeclaration> entry = function(program, options.function());
        if (entry.isEmpty()) {
            report.put("run", false);
            report.put(
                    "problems",
                    List.of(Map.of(
                            "line",
                            0,
                            "code",
                            "UNKNOWN_FUNCTION",
                            "message",
                            "The function " + options.function() + " doesn't exist")));
            report.put("valid", false);
            return report;
        }
        RunnerConsole console = new RunnerConsole(options, Options.vault(options.vault()));
        CursorSettings settings = new CursorSettings(
                CursorSettings.DEFAULT_STACK_SIZE,
                withMinecraft(libraries),
                Clock.fixed(options.time(), options.zone()),
                options.zone(),
                console,
                options.seed());
        Map<String, Value> inputs;
        try {
            inputs = inputs(program, entry.get(), options.parameters(), libraries);
        } catch (IllegalArgumentException e) {
            report.put("run", false);
            report.put(
                    "problems",
                    List.of(Map.of("line", entry.get().line(), "code", "TYPE_MISMATCH", "message", e.getMessage())));
            report.put("valid", false);
            return report;
        }
        Cursor cursor = new Cursor(program, options.function(), inputs, settings);
        int steps = cursor.run(options.maxSteps());
        report.put("run", true);
        report.put("state", cursor.ended() ? cursor.state().name() : "STOPPED");
        report.put("steps", steps);
        if (cursor.ended()) {
            report.put("exit_code", cursor.exitCode());
        }
        if (cursor.state() == CursorState.FINISHED) {
            Map<String, Object> results = new LinkedHashMap<>();
            cursor.results().forEach((name, value) -> results.put(name, JsonValues.tree(value)));
            report.put("results", results);
        }
        if (cursor.state() == CursorState.CRASHED && cursor.error() != null) {
            report.put("error", error(cursor.error(), program, libraries));
        }
        if (!cursor.ended()) {
            report.put(
                    "stopped",
                    cursor.state() == CursorState.WAITING
                            ? "The program waits for a value (INPUT) or for room (WRITE)"
                            : "The program didn't end within " + options.maxSteps() + " steps");
        }
        report.put("screen", console.screen());
        report.put("written", console.written);
        return report;
    }

    /**
     * The blocks of a program as they lie on the sheet, for the 3D views of the website (task 14.7): every line
     * with the state of its line number and its blocks with their position, the ID of the block of the mod, the
     * block state (operators) and their text in the notation.
     */
    public static Map<String, Object> layout(String text, LibraryRegistry libraries, ZoneId zone) {
        Sheet sheet = Notation.parse(text, zone);
        Program program = ProgramParser.parse(sheet);
        Validation validation = Validator.validate(sheet, withMinecraft(libraries));
        List<Map<String, Object>> lines = new ArrayList<>();
        for (Line line : sheet.lines()) {
            if (line.isEmpty()) {
                continue;
            }
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("z", line.z());
            Block first = line.cells().getFirst().block();
            boolean neutral = first instanceof Block.CommentBlock
                    || first instanceof Block.KeywordBlock keyword && keyword.keyword() == Keyword.NOOP;
            entry.put(
                    "state",
                    neutral ? "neutral" : validation.state(line.z()).name().toLowerCase(Locale.ROOT));
            List<Map<String, Object>> blocks = new ArrayList<>();
            for (Line.Cell cell : line.cells()) {
                Map<String, Object> block = new LinkedHashMap<>();
                block.put("x", cell.x());
                block.put("block", "c0de:" + blockId(cell.block()));
                if (cell.block() instanceof Block.OperatorBlock operator) {
                    block.put(
                            "state",
                            "operator="
                                    + (operator.operator() == null
                                            ? "none"
                                            : operator.operator().name().toLowerCase(Locale.ROOT)));
                }
                block.put("text", Notation.format(cell.block()));
                blocks.add(block);
            }
            entry.put("blocks", blocks);
            lines.add(entry);
        }
        Map<String, Object> layout = new LinkedHashMap<>();
        layout.put("program", program.name());
        layout.put("lines", lines);
        return layout;
    }

    /** The ID of the block of the mod that holds a block of the line model (CodeBlockType#id). */
    private static String blockId(Block block) {
        return switch (block) {
            // The block of TYPE is the library type block (CodeBlockType.TYPE_LIBRARY)
            case Block.KeywordBlock keyword when keyword.keyword() == Keyword.TYPE -> "type_library_block";
            case Block.KeywordBlock keyword ->
                (keyword.keyword().isType() ? "type_" : "")
                        + keyword.keyword().name().toLowerCase(Locale.ROOT) + "_block";
            case Block.LabelBlock label -> "label_block";
            case Block.LiteralBlock literal -> "literal_block";
            case Block.OperatorBlock operator -> "operator_block";
            case Block.CommentBlock comment -> "comment_block";
            case Block.TagBlock tag -> "tag_block";
        };
    }

    /** True if the report is of a program that is valid and ran to its end, or that was only validated. */
    public static boolean succeeded(Map<String, Object> report) {
        if (!Boolean.TRUE.equals(report.get("valid"))) {
            return false;
        }
        return !Boolean.TRUE.equals(report.get("run")) || "FINISHED".equals(report.get("state"));
    }

    /**
     * Compares a report with the expected values: every key of a map in {@code expected} must be in the report
     * with the same value; lists must have the same elements, numbers the same value.
     *
     * @return the differences, empty if the report matches
     */
    public static List<String> compare(Object expected, Object actual) {
        List<String> differences = new ArrayList<>();
        compare("", expected, actual, differences);
        return differences;
    }

    private static void compare(String path, Object expected, Object actual, List<String> differences) {
        if (expected instanceof Map<?, ?> map) {
            if (!(actual instanceof Map<?, ?> actualMap)) {
                differences.add(path + ": expected a map, got " + actual);
                return;
            }
            map.forEach((key, value) -> {
                String child = path.isEmpty() ? String.valueOf(key) : path + "." + key;
                if (!actualMap.containsKey(String.valueOf(key))) {
                    differences.add(child + ": missing, expected " + value);
                } else {
                    compare(child, value, actualMap.get(String.valueOf(key)), differences);
                }
            });
        } else if (expected instanceof List<?> list) {
            if (!(actual instanceof List<?> actualList) || actualList.size() != list.size()) {
                differences.add(path + ": expected " + list + ", got " + actual);
                return;
            }
            for (int i = 0; i < list.size(); i++) {
                compare(path + "[" + i + "]", list.get(i), actualList.get(i), differences);
            }
        } else if (expected instanceof Number number && actual instanceof Number other) {
            if (new BigDecimal(number.toString()).compareTo(new BigDecimal(other.toString())) != 0) {
                differences.add(path + ": expected " + expected + ", got " + actual);
            }
        } else if (!Objects.equals(expected, actual)) {
            differences.add(path + ": expected " + expected + ", got " + actual);
        }
    }

    /**
     * The problems of a program, each once and sorted by line (task 15.4): the validation keeps a problem for every
     * line whose state it sets, e.g. for all lines of a function whose declaration is wrong, in no particular order.
     */
    static List<Problem> problems(Validation validation) {
        Map<List<Object>, Problem> distinct = new LinkedHashMap<>();
        validation.problems().values().stream()
                .sorted(Comparator.comparingInt(Problem::line)
                        .thenComparing(problem -> problem.code().name())
                        .thenComparing(Problem::message))
                .forEach(problem ->
                        distinct.putIfAbsent(List.of(problem.line(), problem.code(), problem.message()), problem));
        return List.copyOf(distinct.values());
    }

    /**
     * The lines that don't fit on a sheet (task 18.4): the game only reads the blocks from x=5 to x=28, so a longer
     * line can't be built. The text notation has no such limit; a long expression continues on a continuation line.
     */
    static List<Problem> tooWide(Sheet sheet) {
        List<Problem> problems = new ArrayList<>();
        for (Line line : sheet.lines()) {
            int last = line.cells().stream().mapToInt(Line.Cell::x).max().orElse(SheetGeometry.CODE_MIN_X);
            if (last > SheetGeometry.CODE_MAX_X) {
                problems.add(new Problem(
                        line.z(),
                        ErrorCode.SYNTAX_ERROR_PLACEMENT,
                        "The line is wider than a sheet: it ends at x=" + last + ", but a sheet ends at x="
                                + SheetGeometry.CODE_MAX_X + " (" + SheetGeometry.LINE_LENGTH
                                + " blocks). Continue the expression on a continuation line, or split the statement",
                        false));
            }
        }
        return problems;
    }

    /** The libraries with c0de/minecraft without the game, unless they have it already. */
    private static LibraryRegistry withMinecraft(LibraryRegistry libraries) {
        if (libraries.find(MinecraftLibraryDefinition.NAME).isEmpty()) {
            libraries.add(MinecraftLibraryDefinition.withoutGame());
        }
        return libraries;
    }

    private static Optional<Statement.FunctionDeclaration> function(Program program, String name) {
        return program.statements().stream()
                .filter(Statement.FunctionDeclaration.class::isInstance)
                .map(Statement.FunctionDeclaration.class::cast)
                .filter(function -> function.name().equals(name))
                .findFirst();
    }

    /** The values of the parameters of the entry function, converted to their types like FROM_YAML does. */
    private static Map<String, Value> inputs(
            Program program,
            Statement.FunctionDeclaration function,
            Map<String, Object> parameters,
            LibraryRegistry libraries) {
        TypeRegistry types = structTypes(program, libraries);
        Map<String, Value> inputs = new LinkedHashMap<>();
        for (String name : parameters.keySet()) {
            if (function.parameters().stream()
                    .noneMatch(parameter -> parameter.name().equals(name))) {
                throw new IllegalArgumentException("The function " + function.name() + " has no parameter " + name);
            }
        }
        for (Statement.FunctionDeclaration.Parameter parameter : function.parameters()) {
            if (!parameters.containsKey(parameter.name())) {
                if (parameter.defaultValue() == null) {
                    throw new IllegalArgumentException("The parameter " + parameter.name() + " has no value");
                }
                continue;
            }
            try {
                Type type = types.resolve(parameter.type());
                inputs.put(parameter.name(), JsonValues.read(parameters.get(parameter.name()), type));
            } catch (C0deException e) {
                throw new IllegalArgumentException(
                        "The value of " + parameter.name() + " doesn't fit its type: " + e.getMessage());
            }
        }
        return inputs;
    }

    /** The struct types of the included libraries and of the program, like the trigger block uses them. */
    private static TypeRegistry structTypes(Program program, LibraryRegistry libraries) {
        TypeRegistry types = new TypeRegistry();
        for (Statement statement : program.statements()) {
            if (statement instanceof Statement.Include include) {
                libraries.find(include.library()).ifPresent(library -> {
                    library.types().forEach((name, definition) -> types.add(library.name() + "/" + name, definition));
                    library.libraryTypes().values().forEach(types::addLibraryType);
                });
            }
        }
        for (Statement statement : program.statements()) {
            if (statement instanceof Statement.StructDeclaration struct
                    && types.find(struct.name()).isEmpty()) {
                try {
                    types.add(struct.name(), Declarations.defineStruct(struct, types));
                } catch (C0deException e) {
                    // The cursor crashes when it reaches the declaration
                }
            }
        }
        return types;
    }

    private static Map<String, Object> error(StructValue error, Program program, LibraryRegistry libraries) {
        Map<String, Object> result = new LinkedHashMap<>();
        long code = ((Number) JsonValues.tree(error.get("code"))).longValue();
        result.put("code", code);
        errorName(code, program, libraries).ifPresent(name -> result.put("name", name));
        result.put("message", error.get("message").text());
        result.put("context", error.get("context").text());
        result.put("line", JsonValues.tree(error.get("line")));
        return result;
    }

    /**
     * The name of an error: that of the error of c0de, or for the codes of libraries (from 1000 on) the name of
     * the INTEGER constant with that code in the first library the program includes that has one, e.g.
     * CANVAS_LIMIT for 1100 with c0de_paint/cpaint (task 22.1). Empty for other codes.
     */
    static Optional<String> errorName(long code, Program program, LibraryRegistry libraries) {
        if (code < ErrorCode.FIRST_USER_CODE) {
            return Optional.ofNullable(ErrorCode.of((int) code)).map(ErrorCode::name);
        }
        for (Statement statement : program.statements()) {
            if (statement instanceof Statement.Include include) {
                Optional<String> name = libraries
                        .find(include.library())
                        .flatMap(library -> library.constants().entrySet().stream()
                                .filter(constant ->
                                        constant.getValue() instanceof IntegerValue integer && integer.value() == code)
                                .map(Map.Entry::getKey)
                                .findFirst());
                if (name.isPresent()) {
                    return name;
                }
            }
        }
        return Optional.empty();
    }

    /** The devices of a program in the runner: one screen, the values for INPUT and the keys for INKEY. */
    private static final class RunnerConsole implements Console, Vault.Provider {
        private final Vault vault;
        private final TextScreen screen;
        private final Deque<Object> input;
        private final Deque<String> keys = new ArrayDeque<>();
        private final List<Map<String, Object>> written = new ArrayList<>();

        RunnerConsole(Options options, Vault vault) {
            this.vault = vault == null ? Vault.NONE : vault;
            screen = new TextScreen(options.columns(), options.rows(), 0);
            input = new ArrayDeque<>(options.input());
            options.keys().codePoints().forEach(key -> keys.add(Character.toString(key)));
        }

        /** The rows of the screen without trailing spaces and without the empty rows at the end. */
        List<String> screen() {
            List<String> rows = new ArrayList<>();
            for (TextScreen.Row row : screen.rows()) {
                rows.add(row.text().stripTrailing());
            }
            while (!rows.isEmpty() && rows.getLast().isEmpty()) {
                rows.removeLast();
            }
            return rows;
        }

        @Override
        public void print(String text) {
            screen.println(text);
        }

        @Override
        public Vault vault() {
            return vault;
        }

        @Override
        public boolean write(String name, Value value) {
            return write(name, value, false);
        }

        /** A sensitive value is reported as *** (docs/concept/20-lib-security.md). */
        @Override
        public boolean write(String name, Value value, boolean hidden) {
            written.add(Map.of(name, hidden ? DebugText.HIDDEN : JsonValues.tree(value)));
            return true;
        }

        @Override
        public Optional<Value> input(String name, Type type) {
            if (input.isEmpty()) {
                return Optional.empty();
            }
            return Optional.of(JsonValues.read(input.poll(), type));
        }

        @Override
        public void cls() {
            screen.clear();
        }

        @Override
        public void locate(int row, int column) {
            screen.locate(row, column);
        }

        @Override
        public int row() {
            return screen.row();
        }

        @Override
        public int column() {
            return screen.column();
        }

        @Override
        public void color(int foreground, int background) {
            screen.color(foreground, background);
        }

        @Override
        public String inkey() {
            return keys.isEmpty() ? "" : keys.poll();
        }
    }
}
