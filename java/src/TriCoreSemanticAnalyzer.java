import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class TriCoreSemanticAnalyzer {
    static final class SemanticException extends Exception {
        private final Location location;

        SemanticException(String message, Location location) {
            super(message);
            this.location = location;
        }

        Location location() {
            return location;
        }
    }

    private final Deque<Map<String, Type>> scopes = new ArrayDeque<>();
    private final Map<String, FunctionDeclaration> functions = new LinkedHashMap<>();
    private Type currentReturnType;

    void analyze(List<Statement> statements) throws SemanticException {
        functions.clear();
        for (Statement statement : statements) {
            if (statement instanceof FunctionDeclaration function) {
                if (functions.putIfAbsent(function.name(), function) != null) {
                    throw error("function '" + function.name() + "' is already declared",
                            function.location());
                }
            }
        }

        beginScope();
        try {
            for (Statement statement : statements) {
                if (!(statement instanceof FunctionDeclaration)) {
                    analyzeStatement(statement);
                }
            }
            for (FunctionDeclaration function : functions.values()) {
                analyzeFunction(function);
            }
        } finally {
            endScope();
        }
    }

    private void analyzeFunction(FunctionDeclaration function) throws SemanticException {
        Type previousReturnType = currentReturnType;
        currentReturnType = function.returnType();
        beginScope();
        try {
            for (Parameter parameter : function.parameters()) {
                declare(parameter.name(), parameter.type(), parameter.location());
            }
            analyzeStatement(function.body());
            if (function.returnType() != Type.VOID && !alwaysReturns(function.body())) {
                throw error("function '" + function.name()
                        + "' must return a value on every path", function.location());
            }
        } finally {
            endScope();
            currentReturnType = previousReturnType;
        }
    }

    private boolean alwaysReturns(Statement statement) {
        if (statement instanceof ReturnStatement) {
            return true;
        }
        if (statement instanceof Block block) {
            for (Statement nested : block.statements()) {
                if (alwaysReturns(nested)) {
                    return true;
                }
            }
            return false;
        }
        if (statement instanceof IfStatement conditional) {
            return conditional.elseBranch() != null
                    && alwaysReturns(conditional.thenBranch())
                    && alwaysReturns(conditional.elseBranch());
        }
        return false;
    }

    private void analyzeStatement(Statement statement) throws SemanticException {
        if (statement instanceof VariableDeclaration declaration) {
            if (scopes.size() == 1 && functions.containsKey(declaration.name())) {
                throw error("'" + declaration.name() + "' is already declared as a function",
                        declaration.location());
            }
            if (declaration.initializer() != null) {
                Type initializerType = analyzeExpression(
                        declaration.initializer(), declaration.type());
                requireAssignable(declaration.type(), initializerType,
                        declaration.initializer().location());
            }
            declare(declaration.name(), declaration.type(), declaration.location());
            return;
        }
        if (statement instanceof Block block) {
            beginScope();
            try {
                for (Statement nested : block.statements()) {
                    analyzeStatement(nested);
                }
            } finally {
                endScope();
            }
            return;
        }
        if (statement instanceof ExpressionStatement expressionStatement) {
            analyzeExpression(expressionStatement.expression());
            return;
        }
        if (statement instanceof PrintStatement print) {
            Type type = analyzeExpression(print.expression());
            if (type == Type.VOID) {
                throw error("print cannot display a void expression", print.location());
            }
            return;
        }
        if (statement instanceof IfStatement conditional) {
            requireBoolean(analyzeExpression(conditional.condition()),
                    conditional.condition().location(), "if condition");
            analyzeBranch(conditional.thenBranch());
            if (conditional.elseBranch() != null) {
                analyzeBranch(conditional.elseBranch());
            }
            return;
        }
        if (statement instanceof WhileStatement loop) {
            requireBoolean(analyzeExpression(loop.condition()), loop.condition().location(),
                    "while condition");
            analyzeBranch(loop.body());
            return;
        }
        if (statement instanceof ForStatement loop) {
            beginScope();
            try {
                if (loop.initializer() != null) {
                    analyzeStatement(loop.initializer());
                }
                if (loop.condition() != null) {
                    requireBoolean(analyzeExpression(loop.condition()), loop.condition().location(),
                            "for-loop condition");
                }
                if (loop.increment() != null) {
                    analyzeExpression(loop.increment());
                }
                analyzeBranch(loop.body());
            } finally {
                endScope();
            }
            return;
        }
        if (statement instanceof ReturnStatement returned) {
            if (currentReturnType == null) {
                if (returned.value() != null) {
                    analyzeExpression(returned.value());
                }
                return;
            }
            if (currentReturnType == Type.VOID) {
                if (returned.value() != null) {
                    throw error("void function cannot return a value", returned.location());
                }
                return;
            }
            if (returned.value() == null) {
                throw error("non-void function must return a value", returned.location());
            }
            Type valueType = analyzeExpression(returned.value(), currentReturnType);
            requireAssignable(currentReturnType, valueType, returned.value().location());
            return;
        }
        if (statement instanceof FunctionDeclaration function) {
            throw error("functions can only be declared at top level", function.location());
        }
    }

    private void analyzeBranch(Statement statement) throws SemanticException {
        beginScope();
        try {
            analyzeStatement(statement);
        } finally {
            endScope();
        }
    }

    private Type analyzeExpression(Expression expression) throws SemanticException {
        return analyzeExpression(expression, null);
    }

    private Type analyzeExpression(Expression expression, Type expectedType)
            throws SemanticException {
        if (expression instanceof Literal literal) {
            return literal.type();
        }
        if (expression instanceof Variable variable) {
            Type type = findVariable(variable.name());
            if (type == null) {
                throw error("variable '" + variable.name() + "' is not declared",
                        variable.location());
            }
            return type;
        }
        if (expression instanceof Assignment assignment) {
            Type variableType = analyzeExpression(assignment.target());
            Type valueType = analyzeExpression(assignment.value(), variableType);
            requireAssignable(variableType, valueType, assignment.value().location());
            return variableType;
        }
        if (expression instanceof ArrayAccess access) {
            Type arrayType = analyzeExpression(access.array());
            if (!arrayType.isArray()) {
                throw error("indexing requires an array", access.location());
            }
            requireType(Type.INT, analyzeExpression(access.index()), access.index().location(),
                    "array index must be int");
            return arrayType.elementType();
        }
        if (expression instanceof ArrayLiteral literal) {
            return analyzeArrayLiteral(literal, expectedType);
        }
        if (expression instanceof Call call) {
            FunctionDeclaration function = functions.get(call.name());
            if (function == null) {
                throw error("function '" + call.name() + "' is not declared", call.location());
            }
            if (call.arguments().size() != function.parameters().size()) {
                throw error("function '" + call.name() + "' expects "
                        + function.parameters().size() + " argument(s)", call.location());
            }
            for (int index = 0; index < call.arguments().size(); index++) {
                Expression argument = call.arguments().get(index);
                Type parameterType = function.parameters().get(index).type();
                Type argumentType = analyzeExpression(argument, parameterType);
                requireAssignable(parameterType, argumentType, argument.location());
            }
            return function.returnType();
        }
        if (expression instanceof Unary unary) {
            Type operandType = analyzeExpression(unary.operand());
            if (unary.operator().equals("!")) {
                requireType(Type.BOOL, operandType, unary.operand().location(),
                        "operator '!' requires a bool operand");
                return Type.BOOL;
            }
            if (!isNumeric(operandType)) {
                throw error("unary '-' requires a numeric operand", unary.location());
            }
            return operandType;
        }
        return analyzeBinary((Binary) expression);
    }

    private Type analyzeArrayLiteral(ArrayLiteral literal, Type expectedType)
            throws SemanticException {
        Type elementType = expectedType != null && expectedType.isArray()
                ? expectedType.elementType() : null;
        if (literal.elements().isEmpty() && elementType == null) {
            throw error("empty array literal requires an array type context", literal.location());
        }
        for (Expression element : literal.elements()) {
            Type currentType = analyzeExpression(element, elementType);
            if (elementType == null) {
                if (currentType == Type.VOID || currentType.isArray()) {
                    throw error("array elements must be scalar values", element.location());
                }
                elementType = currentType;
            } else if (expectedType == null && isNumeric(elementType)
                    && isNumeric(currentType)) {
                if (currentType == Type.FLOAT) {
                    elementType = Type.FLOAT;
                }
            } else {
                requireAssignable(elementType, currentType, element.location());
            }
        }
        if (expectedType != null && !expectedType.isArray()) {
            throw error("array literal requires an array type", literal.location());
        }
        return Type.arrayOf(elementType);
    }

    private Type analyzeBinary(Binary binary) throws SemanticException {
        Type left = analyzeExpression(binary.left());
        Type right = analyzeExpression(binary.right());
        String operator = binary.operator();

        if (operator.equals("&&") || operator.equals("||")) {
            requireType(Type.BOOL, left, binary.left().location(),
                    "logical operators require bool operands");
            requireType(Type.BOOL, right, binary.right().location(),
                    "logical operators require bool operands");
            return Type.BOOL;
        }

        if (operator.equals("==") || operator.equals("!=")) {
            if (!(left == right || isNumeric(left) && isNumeric(right))) {
                throw error("equality operands must have compatible types", binary.location());
            }
            return Type.BOOL;
        }

        if (operator.equals("<") || operator.equals("<=")
                || operator.equals(">") || operator.equals(">=")) {
            if (!(isNumeric(left) && isNumeric(right)
                    || left == Type.CHAR && right == Type.CHAR)) {
                throw error("comparison operands must be numeric or char", binary.location());
            }
            return Type.BOOL;
        }

        if (operator.equals("+") || operator.equals("-")
                || operator.equals("*") || operator.equals("/")
                || operator.equals("%")) {
            if (!isNumeric(left) || !isNumeric(right)) {
                throw error("arithmetic operators require numeric operands", binary.location());
            }
            return left == Type.FLOAT || right == Type.FLOAT ? Type.FLOAT : Type.INT;
        }
        throw error("unsupported operator '" + operator + "'", binary.location());
    }

    private void declare(String name, Type type, Location location) throws SemanticException {
        Map<String, Type> scope = scopes.peek();
        if (scope.containsKey(name)) {
            throw error("variable '" + name + "' is already declared", location);
        }
        scope.put(name, type);
    }

    private void requireAssignable(Type destination, Type source, Location location)
            throws SemanticException {
        if (destination != source && !(destination == Type.FLOAT && source == Type.INT)) {
            throw error("cannot assign " + displayType(source) + " to "
                    + displayType(destination), location);
        }
    }

    private String displayType(Type type) {
        return switch (type) {
            case INT_ARRAY -> "int[]";
            case FLOAT_ARRAY -> "float[]";
            case BOOL_ARRAY -> "bool[]";
            case CHAR_ARRAY -> "char[]";
            case STRING_ARRAY -> "string[]";
            default -> type.name().toLowerCase();
        };
    }

    private void requireBoolean(Type type, Location location, String context)
            throws SemanticException {
        requireType(Type.BOOL, type, location, context + " must be bool");
    }

    private void requireType(Type expected, Type actual, Location location, String message)
            throws SemanticException {
        if (expected != actual) {
            throw error(message, location);
        }
    }

    private Type findVariable(String name) {
        for (Map<String, Type> scope : scopes) {
            Type type = scope.get(name);
            if (type != null) {
                return type;
            }
        }
        return null;
    }

    private static boolean isNumeric(Type type) {
        return type == Type.INT || type == Type.FLOAT;
    }

    private void beginScope() {
        scopes.push(new HashMap<>());
    }

    private void endScope() {
        scopes.pop();
    }

    private SemanticException error(String message, Location location) {
        return new SemanticException(message, location);
    }
}
