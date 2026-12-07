import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

final class TriCoreInterpreter {
    static final int MAX_STEPS = 100_000;
    static final int MAX_OUTPUT_BYTES = 64 * 1024;
    private static final String TRUNCATION_MARKER = "\n[output truncated]";

    record Result(String output, boolean outputTruncated) {
    }

    static final class RuntimeExceptionWithLocation extends Exception {
        private final Location location;

        RuntimeExceptionWithLocation(String message, Location location) {
            super(message);
            this.location = location;
        }

        Location location() {
            return location;
        }
    }

    private static final class Cell {
        private final Type type;
        private Object value;

        private Cell(Type type) {
            this.type = type;
            this.value = defaultValue(type);
        }
    }

    private static final class Environment {
        private final Deque<Map<String, Cell>> scopes = new ArrayDeque<>();

        private Environment() {
            beginScope();
        }

        private void beginScope() {
            scopes.push(new HashMap<>());
        }

        private void endScope() {
            scopes.pop();
        }

        private void define(String name, Type type, Object value) {
            Cell cell = new Cell(type);
            cell.value = coerce(type, value);
            scopes.peek().put(name, cell);
        }

        private Object get(String name) {
            return find(name).value;
        }

        private Object assign(String name, Object value) {
            Cell cell = find(name);
            cell.value = coerce(cell.type, value);
            return cell.value;
        }

        private Cell find(String name) {
            for (Map<String, Cell> scope : scopes) {
                Cell cell = scope.get(name);
                if (cell != null) {
                    return cell;
                }
            }
            throw new IllegalStateException("semantic analysis missed variable " + name);
        }
    }

    private static final class ReturnSignal extends RuntimeException {
        private static final long serialVersionUID = 1L;
        private static final ReturnSignal INSTANCE = new ReturnSignal();

        private ReturnSignal() {
            super(null, null, false, false);
        }
    }

    private static final class OutputLimitSignal extends RuntimeException {
        private static final long serialVersionUID = 1L;
        private static final OutputLimitSignal INSTANCE = new OutputLimitSignal();

        private OutputLimitSignal() {
            super(null, null, false, false);
        }
    }

    private final Environment environment = new Environment();
    private final StringBuilder output = new StringBuilder();
    private int steps;
    private int outputBytes;
    private boolean outputTruncated;

    Result execute(List<Statement> statements) throws RuntimeExceptionWithLocation {
        try {
            for (Statement statement : statements) {
                executeStatement(statement);
            }
        } catch (ReturnSignal ignored) {
            // A top-level return terminates this single-file program.
        } catch (OutputLimitSignal ignored) {
            // Output is intentionally bounded to protect the command-line tool.
        }
        return new Result(output.toString(), outputTruncated);
    }

    private void executeStatement(Statement statement) throws RuntimeExceptionWithLocation {
        tick(statement.location());
        if (statement instanceof VariableDeclaration declaration) {
            Object value = declaration.initializer() == null
                    ? defaultValue(declaration.type())
                    : evaluate(declaration.initializer());
            environment.define(declaration.name(), declaration.type(), value);
            return;
        }
        if (statement instanceof Block block) {
            environment.beginScope();
            try {
                for (Statement nested : block.statements()) {
                    executeStatement(nested);
                }
            } finally {
                environment.endScope();
            }
            return;
        }
        if (statement instanceof ExpressionStatement expressionStatement) {
            evaluate(expressionStatement.expression());
            return;
        }
        if (statement instanceof PrintStatement print) {
            appendOutput(String.valueOf(evaluate(print.expression())) + "\n", print.location());
            return;
        }
        if (statement instanceof IfStatement conditional) {
            if (isTrue(evaluate(conditional.condition()))) {
                executeScoped(conditional.thenBranch());
            } else if (conditional.elseBranch() != null) {
                executeScoped(conditional.elseBranch());
            }
            return;
        }
        if (statement instanceof WhileStatement loop) {
            while (isTrue(evaluate(loop.condition()))) {
                tick(loop.location());
                executeScoped(loop.body());
            }
            return;
        }
        if (statement instanceof ForStatement loop) {
            environment.beginScope();
            try {
                if (loop.initializer() != null) {
                    executeStatement(loop.initializer());
                }
                while (loop.condition() == null || isTrue(evaluate(loop.condition()))) {
                    tick(loop.location());
                    executeScoped(loop.body());
                    if (loop.increment() != null) {
                        evaluate(loop.increment());
                    }
                }
            } finally {
                environment.endScope();
            }
            return;
        }
        if (statement instanceof ReturnStatement returned) {
            if (returned.value() != null) {
                evaluate(returned.value());
            }
            throw ReturnSignal.INSTANCE;
        }
    }

    private void executeScoped(Statement statement) throws RuntimeExceptionWithLocation {
        environment.beginScope();
        try {
            executeStatement(statement);
        } finally {
            environment.endScope();
        }
    }

    private Object evaluate(Expression expression) throws RuntimeExceptionWithLocation {
        tick(expression.location());
        if (expression instanceof Literal literal) {
            return literal.value();
        }
        if (expression instanceof Variable variable) {
            return environment.get(variable.name());
        }
        if (expression instanceof Assignment assignment) {
            return environment.assign(assignment.name(), evaluate(assignment.value()));
        }
        if (expression instanceof Unary unary) {
            Object operand = evaluate(unary.operand());
            return unary.operator().equals("!")
                    ? !isTrue(operand)
                    : negate(operand, unary.location());
        }
        return evaluateBinary((Binary) expression);
    }

    private Object evaluateBinary(Binary binary) throws RuntimeExceptionWithLocation {
        Object left = evaluate(binary.left());
        if (binary.operator().equals("&&")) {
            return isTrue(left) && isTrue(evaluate(binary.right()));
        }
        if (binary.operator().equals("||")) {
            return isTrue(left) || isTrue(evaluate(binary.right()));
        }

        Object right = evaluate(binary.right());
        return switch (binary.operator()) {
            case "+" -> arithmetic(left, right, '+', binary.location());
            case "-" -> arithmetic(left, right, '-', binary.location());
            case "*" -> arithmetic(left, right, '*', binary.location());
            case "/" -> arithmetic(left, right, '/', binary.location());
            case "%" -> arithmetic(left, right, '%', binary.location());
            case "==" -> valuesEqual(left, right);
            case "!=" -> !valuesEqual(left, right);
            case "<" -> compare(left, right, binary.location()) < 0;
            case "<=" -> compare(left, right, binary.location()) <= 0;
            case ">" -> compare(left, right, binary.location()) > 0;
            case ">=" -> compare(left, right, binary.location()) >= 0;
            default -> throw new IllegalStateException("semantic analysis missed operator");
        };
    }

    private Object arithmetic(Object left, Object right, char operator, Location location)
            throws RuntimeExceptionWithLocation {
        if (isFloating(left) || isFloating(right)) {
            double first = asDouble(left);
            double second = asDouble(right);
            if ((operator == '/' || operator == '%') && second == 0.0) {
                throw runtimeError("division by zero", location);
            }
            return switch (operator) {
                case '+' -> first + second;
                case '-' -> first - second;
                case '*' -> first * second;
                case '/' -> first / second;
                case '%' -> first % second;
                default -> throw new IllegalStateException("unknown arithmetic operator");
            };
        }

        int first = (Integer) left;
        int second = (Integer) right;
        if ((operator == '/' || operator == '%') && second == 0) {
            throw runtimeError("division by zero", location);
        }
        return switch (operator) {
            case '+' -> first + second;
            case '-' -> first - second;
            case '*' -> first * second;
            case '/' -> first / second;
            case '%' -> first % second;
            default -> throw new IllegalStateException("unknown arithmetic operator");
        };
    }

    private Object negate(Object value, Location location) throws RuntimeExceptionWithLocation {
        if (value instanceof Integer integer) {
            if (integer == Integer.MIN_VALUE) {
                throw runtimeError("integer overflow in unary '-'", location);
            }
            return -integer;
        }
        return -((Double) value);
    }

    private int compare(Object left, Object right, Location location)
            throws RuntimeExceptionWithLocation {
        if (left instanceof Character first && right instanceof Character second) {
            return Character.compare(first, second);
        }
        if (left instanceof Number && right instanceof Number) {
            return Double.compare(asDouble(left), asDouble(right));
        }
        throw runtimeError("values cannot be compared", location);
    }

    private boolean valuesEqual(Object left, Object right) {
        if (left instanceof Number && right instanceof Number) {
            return Double.compare(asDouble(left), asDouble(right)) == 0;
        }
        return Objects.equals(left, right);
    }

    private void appendOutput(String text, Location location)
            throws RuntimeExceptionWithLocation {
        int bytes = text.getBytes(StandardCharsets.UTF_8).length;
        if (outputBytes + bytes <= MAX_OUTPUT_BYTES) {
            output.append(text);
            outputBytes += bytes;
            return;
        }

        int markerBytes = TRUNCATION_MARKER.getBytes(StandardCharsets.UTF_8).length;
        String prefix = utf8Prefix(output.toString() + text, MAX_OUTPUT_BYTES - markerBytes);
        output.setLength(0);
        output.append(prefix).append(TRUNCATION_MARKER);
        outputBytes = prefix.getBytes(StandardCharsets.UTF_8).length + markerBytes;
        outputTruncated = true;
        throw OutputLimitSignal.INSTANCE;
    }

    private static String utf8Prefix(String value, int maxBytes) {
        int bytes = 0;
        int end = 0;
        while (end < value.length()) {
            int codePoint = value.codePointAt(end);
            int codePointBytes = codePoint <= 0x7f ? 1 : codePoint <= 0x7ff ? 2
                    : codePoint <= 0xffff ? 3 : 4;
            if (bytes + codePointBytes > maxBytes) {
                break;
            }
            bytes += codePointBytes;
            end += Character.charCount(codePoint);
        }
        return value.substring(0, end);
    }

    private void tick(Location location) throws RuntimeExceptionWithLocation {
        steps++;
        if (steps > MAX_STEPS) {
            throw runtimeError("execution step limit exceeded", location);
        }
    }

    private static Object defaultValue(Type type) {
        return switch (type) {
            case INT -> 0;
            case FLOAT -> 0.0;
            case BOOL -> false;
            case CHAR -> '\0';
            case STRING -> "";
        };
    }

    private static Object coerce(Type type, Object value) {
        return type == Type.FLOAT && value instanceof Integer integer
                ? integer.doubleValue()
                : value;
    }

    private static boolean isTrue(Object value) {
        return (Boolean) value;
    }

    private static boolean isFloating(Object value) {
        return value instanceof Double;
    }

    private static double asDouble(Object value) {
        return value instanceof Integer integer ? integer.doubleValue() : (Double) value;
    }

    private RuntimeExceptionWithLocation runtimeError(String message, Location location) {
        return new RuntimeExceptionWithLocation(message, location);
    }
}
