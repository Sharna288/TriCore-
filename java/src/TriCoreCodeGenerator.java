import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class TriCoreCodeGenerator {
    private record Binding(String generatedName, Type type) {
    }

    private final StringBuilder source = new StringBuilder();
    private final Deque<Map<String, Binding>> scopes = new ArrayDeque<>();
    private final Map<String, String> functionNames = new HashMap<>();
    private final Map<String, FunctionDeclaration> functions = new HashMap<>();
    private int variableCounter;
    private int functionCounter;
    private int indentation;
    private Type currentReturnType;

    String generate(List<Statement> statements) {
        source.setLength(0);
        scopes.clear();
        functions.clear();
        functionNames.clear();
        variableCounter = 0;
        functionCounter = 0;
        indentation = 0;
        beginScope();

        for (Statement statement : statements) {
            if (statement instanceof FunctionDeclaration function) {
                functions.put(function.name(), function);
                functionNames.put(function.name(), "fn" + functionCounter++);
            } else if (statement instanceof VariableDeclaration declaration) {
                declare(declaration.name(), declaration.type());
            }
        }

        line("final class TriCoreGenerated {");
        indentation++;
        line("private TriCoreGenerated() {}");
        line("private static void discard(Object value) {}");
        for (Statement statement : statements) {
            if (statement instanceof VariableDeclaration declaration) {
                Binding binding = find(declaration.name());
                line("private static " + javaType(declaration.type()) + " "
                        + binding.generatedName() + " = " + defaultValue(declaration.type()) + ";");
            }
        }
        for (Statement statement : statements) {
            if (statement instanceof FunctionDeclaration function) {
                emitFunction(function);
            }
        }
        line("public static void main(String[] args) {");
        indentation++;
        for (Statement statement : statements) {
            if (!(statement instanceof FunctionDeclaration)) {
                emitStatement(statement, true);
            }
        }
        indentation--;
        line("}");
        indentation--;
        line("}");
        endScope();
        return source.toString();
    }

    private void emitFunction(FunctionDeclaration function) {
        currentReturnType = function.returnType();
        StringBuilder parameters = new StringBuilder();
        beginScope();
        for (int index = 0; index < function.parameters().size(); index++) {
            Parameter parameter = function.parameters().get(index);
            Binding binding = declare(parameter.name(), parameter.type());
            if (index > 0) {
                parameters.append(", ");
            }
            parameters.append(javaType(parameter.type())).append(' ')
                    .append(binding.generatedName());
        }
        line("private static " + javaType(function.returnType()) + " "
                + functionNames.get(function.name()) + "(" + parameters + ") {");
        indentation++;
        emitStatement(function.body(), false);
        indentation--;
        line("}");
        endScope();
        currentReturnType = null;
    }

    private void emitStatement(Statement statement, boolean topLevel) {
        if (statement instanceof VariableDeclaration declaration) {
            if (topLevel) {
                if (declaration.initializer() != null) {
                    line(find(declaration.name()).generatedName() + " = "
                            + expression(declaration.initializer(), declaration.type()) + ";");
                }
            } else {
                Binding binding = declare(declaration.name(), declaration.type());
                String value = declaration.initializer() == null
                        ? defaultValue(declaration.type())
                        : expression(declaration.initializer(), declaration.type());
                line(javaType(declaration.type()) + " " + binding.generatedName()
                        + " = " + value + ";");
            }
            return;
        }
        if (statement instanceof FunctionDeclaration) {
            return;
        }
        if (statement instanceof Block block) {
            line("{");
            indentation++;
            beginScope();
            for (Statement nested : block.statements()) {
                emitStatement(nested, false);
            }
            endScope();
            indentation--;
            line("}");
            return;
        }
        if (statement instanceof ExpressionStatement expressionStatement) {
            line(statementExpression(expressionStatement.expression()) + ";");
            return;
        }
        if (statement instanceof PrintStatement print) {
            if (typeOf(print.expression()).isArray()) {
                line("System.out.println(java.util.Arrays.toString("
                        + expression(print.expression(), null) + "));");
            } else {
                line("System.out.println(" + expression(print.expression(), null) + ");");
            }
            return;
        }
        if (statement instanceof IfStatement conditional) {
            line("if (" + expression(conditional.condition(), Type.BOOL) + ") ");
            emitStatement(conditional.thenBranch(), false);
            if (conditional.elseBranch() != null) {
                line("else ");
                emitStatement(conditional.elseBranch(), false);
            }
            return;
        }
        if (statement instanceof WhileStatement loop) {
            line("while (" + expression(loop.condition(), Type.BOOL) + ") ");
            emitStatement(loop.body(), false);
            return;
        }
        if (statement instanceof ForStatement loop) {
            beginScope();
            String initializer = loop.initializer() == null ? ""
                    : inlineInitializer(loop.initializer());
            String condition = loop.condition() == null ? ""
                    : expression(loop.condition(), Type.BOOL);
            String increment = loop.increment() == null ? ""
                    : statementExpression(loop.increment());
            line("for (" + initializer + "; " + condition + "; " + increment + ") ");
            emitStatement(loop.body(), false);
            endScope();
            return;
        }
        if (statement instanceof ReturnStatement returned) {
            if (currentReturnType == null) {
                if (returned.value() != null) {
                    Expression value = returned.value();
                    line(statementExpression(value) + ";");
                }
                line("return;");
            } else if (returned.value() == null) {
                line("return;");
            } else {
                line("return " + expression(returned.value(), currentReturnType) + ";");
            }
            return;
        }
        if (statement instanceof EmptyStatement) {
            line(";");
        }
    }

    private String inlineInitializer(Statement statement) {
        if (statement instanceof VariableDeclaration declaration) {
            Binding binding = declare(declaration.name(), declaration.type());
            String value = declaration.initializer() == null
                    ? defaultValue(declaration.type())
                    : expression(declaration.initializer(), declaration.type());
            return javaType(declaration.type()) + " " + binding.generatedName() + " = " + value;
        }
        if (statement instanceof ExpressionStatement expressionStatement) {
            return statementExpression(expressionStatement.expression());
        }
        return "";
    }

    private String statementExpression(Expression value) {
        if (value instanceof Assignment assignment) {
            Type targetType = typeOf(assignment.target());
            return expression(assignment.target(), null) + " = "
                    + expression(assignment.value(), targetType);
        }
        String generated = expression(value, null);
        return typeOf(value) == Type.VOID || value instanceof Call
                ? generated : "discard(" + generated + ")";
    }

    private String expression(Expression expression, Type expectedType) {
        if (expression instanceof Literal literal) {
            return literal(literal);
        }
        if (expression instanceof Variable variable) {
            return find(variable.name()).generatedName();
        }
        if (expression instanceof Assignment assignment) {
            Type targetType = typeOf(assignment.target());
            return "(" + expression(assignment.target(), null) + " = "
                    + expression(assignment.value(), targetType) + ")";
        }
        if (expression instanceof ArrayAccess access) {
            return expression(access.array(), null) + "["
                    + expression(access.index(), Type.INT) + "]";
        }
        if (expression instanceof ArrayLiteral literal) {
            Type type = expectedType != null && expectedType.isArray()
                    ? expectedType : typeOf(literal);
            StringBuilder values = new StringBuilder();
            for (int index = 0; index < literal.elements().size(); index++) {
                if (index > 0) {
                    values.append(", ");
                }
                values.append(expression(literal.elements().get(index), type.elementType()));
            }
            return "new " + javaType(type.elementType()) + "[]{" + values + "}";
        }
        if (expression instanceof Call call) {
            FunctionDeclaration function = functions.get(call.name());
            StringBuilder arguments = new StringBuilder();
            for (int index = 0; index < call.arguments().size(); index++) {
                if (index > 0) {
                    arguments.append(", ");
                }
                arguments.append(expression(call.arguments().get(index),
                        function.parameters().get(index).type()));
            }
            return functionNames.get(call.name()) + "(" + arguments + ")";
        }
        if (expression instanceof Unary unary) {
            return "(" + unary.operator() + expression(unary.operand(), null) + ")";
        }
        Binary binary = (Binary) expression;
        if ((binary.operator().equals("==") || binary.operator().equals("!="))
                && typeOf(binary.left()) == Type.STRING) {
            String equals = "java.util.Objects.equals("
                    + expression(binary.left(), null) + ", "
                    + expression(binary.right(), null) + ")";
            return binary.operator().equals("==") ? equals : "(!" + equals + ")";
        }
        return "(" + expression(binary.left(), null) + " " + binary.operator() + " "
                + expression(binary.right(), null) + ")";
    }

    private Type typeOf(Expression expression) {
        if (expression instanceof Literal literal) {
            return literal.type();
        }
        if (expression instanceof Variable variable) {
            return find(variable.name()).type();
        }
        if (expression instanceof Assignment assignment) {
            return typeOf(assignment.target());
        }
        if (expression instanceof ArrayAccess access) {
            return typeOf(access.array()).elementType();
        }
        if (expression instanceof ArrayLiteral literal) {
            if (literal.elements().isEmpty()) {
                throw new IllegalStateException("empty array literal needs an expected type");
            }
            Type elementType = typeOf(literal.elements().get(0));
            for (int index = 1; index < literal.elements().size(); index++) {
                if (typeOf(literal.elements().get(index)) == Type.FLOAT) {
                    elementType = Type.FLOAT;
                }
            }
            return Type.arrayOf(elementType);
        }
        if (expression instanceof Call call) {
            return functions.get(call.name()).returnType();
        }
        if (expression instanceof Unary unary) {
            return unary.operator().equals("!") ? Type.BOOL : typeOf(unary.operand());
        }
        Binary binary = (Binary) expression;
        return switch (binary.operator()) {
            case "&&", "||", "==", "!=", "<", "<=", ">", ">=" -> Type.BOOL;
            default -> typeOf(binary.left()) == Type.FLOAT
                    || typeOf(binary.right()) == Type.FLOAT ? Type.FLOAT : Type.INT;
        };
    }

    private String literal(Literal literal) {
        return switch (literal.type()) {
            case STRING -> quote((String) literal.value());
            case CHAR -> "'" + escape((Character) literal.value(), true) + "'";
            case FLOAT -> Double.toString((Double) literal.value());
            case INT, BOOL -> literal.value().toString();
            default -> throw new IllegalStateException("unsupported literal type");
        };
    }

    private String quote(String value) {
        StringBuilder quoted = new StringBuilder("\"");
        for (int index = 0; index < value.length(); index++) {
            quoted.append(escape(value.charAt(index), false));
        }
        return quoted.append('"').toString();
    }

    private String escape(char value, boolean characterLiteral) {
        return switch (value) {
            case '\\' -> "\\\\";
            case '"' -> characterLiteral ? "\"" : "\\\"";
            case '\'' -> characterLiteral ? "\\'" : "'";
            case '\n' -> "\\n";
            case '\r' -> "\\r";
            case '\t' -> "\\t";
            case '\b' -> "\\b";
            case '\f' -> "\\f";
            case '\0' -> "\\000";
            default -> value < 0x20 || value == 0x7f
                    ? String.format("\\%03o", (int) value) : String.valueOf(value);
        };
    }

    private String javaType(Type type) {
        return switch (type) {
            case INT -> "int";
            case FLOAT -> "double";
            case BOOL -> "boolean";
            case CHAR -> "char";
            case STRING -> "String";
            case VOID -> "void";
            case INT_ARRAY -> "int[]";
            case FLOAT_ARRAY -> "double[]";
            case BOOL_ARRAY -> "boolean[]";
            case CHAR_ARRAY -> "char[]";
            case STRING_ARRAY -> "String[]";
        };
    }

    private String defaultValue(Type type) {
        return switch (type) {
            case INT -> "0";
            case FLOAT -> "0.0";
            case BOOL -> "false";
            case CHAR -> "'\\000'";
            case STRING -> "\"\"";
            case INT_ARRAY -> "new int[0]";
            case FLOAT_ARRAY -> "new double[0]";
            case BOOL_ARRAY -> "new boolean[0]";
            case CHAR_ARRAY -> "new char[0]";
            case STRING_ARRAY -> "new String[0]";
            case VOID -> "null";
        };
    }

    private Binding declare(String name, Type type) {
        Binding binding = new Binding("v" + variableCounter++, type);
        scopes.peek().put(name, binding);
        return binding;
    }

    private Binding find(String name) {
        for (Map<String, Binding> scope : scopes) {
            Binding binding = scope.get(name);
            if (binding != null) {
                return binding;
            }
        }
        throw new IllegalStateException("semantic analysis missed variable " + name);
    }

    private void beginScope() {
        scopes.push(new HashMap<>());
    }

    private void endScope() {
        scopes.pop();
    }

    private void line(String value) {
        source.append("    ".repeat(indentation)).append(value).append('\n');
    }
}
