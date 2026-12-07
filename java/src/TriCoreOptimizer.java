import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

final class TriCoreOptimizer {
    List<Statement> optimize(List<Statement> statements) {
        List<Statement> optimized = new ArrayList<>(statements.size());
        for (Statement statement : statements) {
            optimized.add(optimizeStatement(statement));
        }
        return List.copyOf(optimized);
    }

    private Statement optimizeStatement(Statement statement) {
        if (statement instanceof VariableDeclaration declaration) {
            return new VariableDeclaration(declaration.type(), declaration.name(),
                    optimizeExpression(declaration.initializer()), declaration.location());
        }
        if (statement instanceof Block block) {
            List<Statement> nested = new ArrayList<>(block.statements().size());
            for (Statement child : block.statements()) {
                nested.add(optimizeStatement(child));
            }
            return new Block(nested, block.location());
        }
        if (statement instanceof FunctionDeclaration function) {
            return new FunctionDeclaration(function.returnType(), function.name(),
                    function.parameters(),
                    (Block) optimizeStatement(function.body()), function.location());
        }
        if (statement instanceof ExpressionStatement expression) {
            return new ExpressionStatement(
                    optimizeExpression(expression.expression()), expression.location());
        }
        if (statement instanceof PrintStatement print) {
            return new PrintStatement(optimizeExpression(print.expression()), print.location());
        }
        if (statement instanceof IfStatement conditional) {
            return new IfStatement(optimizeExpression(conditional.condition()),
                    optimizeStatement(conditional.thenBranch()),
                    conditional.elseBranch() == null ? null
                            : optimizeStatement(conditional.elseBranch()),
                    conditional.location());
        }
        if (statement instanceof WhileStatement loop) {
            return new WhileStatement(optimizeExpression(loop.condition()),
                    optimizeStatement(loop.body()), loop.location());
        }
        if (statement instanceof ForStatement loop) {
            return new ForStatement(loop.initializer() == null ? null
                    : optimizeStatement(loop.initializer()),
                    optimizeExpression(loop.condition()), optimizeExpression(loop.increment()),
                    optimizeStatement(loop.body()), loop.location());
        }
        if (statement instanceof ReturnStatement returned) {
            return new ReturnStatement(optimizeExpression(returned.value()), returned.location());
        }
        return statement;
    }

    private Expression optimizeExpression(Expression expression) {
        if (expression == null || expression instanceof Literal || expression instanceof Variable) {
            return expression;
        }
        if (expression instanceof Assignment assignment) {
            return new Assignment(optimizeExpression(assignment.target()),
                    optimizeExpression(assignment.value()), assignment.location());
        }
        if (expression instanceof ArrayAccess access) {
            return new ArrayAccess(optimizeExpression(access.array()),
                    optimizeExpression(access.index()), access.location());
        }
        if (expression instanceof ArrayLiteral array) {
            List<Expression> elements = new ArrayList<>(array.elements().size());
            for (Expression element : array.elements()) {
                elements.add(optimizeExpression(element));
            }
            return new ArrayLiteral(elements, array.location());
        }
        if (expression instanceof Call call) {
            List<Expression> arguments = new ArrayList<>(call.arguments().size());
            for (Expression argument : call.arguments()) {
                arguments.add(optimizeExpression(argument));
            }
            return new Call(call.name(), arguments, call.location());
        }
        if (expression instanceof Unary unary) {
            Unary optimized = new Unary(unary.operator(),
                    optimizeExpression(unary.operand()), unary.location());
            return foldUnary(optimized);
        }
        Binary binary = (Binary) expression;
        Binary optimized = new Binary(optimizeExpression(binary.left()), binary.operator(),
                optimizeExpression(binary.right()), binary.location());
        return foldBinary(optimized);
    }

    private Expression foldUnary(Unary unary) {
        if (!(unary.operand() instanceof Literal literal)) {
            return unary;
        }
        if (unary.operator().equals("!") && literal.type() == Type.BOOL) {
            return new Literal(!(Boolean) literal.value(), Type.BOOL, unary.location());
        }
        if (unary.operator().equals("-") && literal.type() == Type.INT) {
            int value = (Integer) literal.value();
            if (value != Integer.MIN_VALUE) {
                return new Literal(-value, Type.INT, unary.location());
            }
        }
        if (unary.operator().equals("-") && literal.type() == Type.FLOAT) {
            return new Literal(-((Double) literal.value()), Type.FLOAT, unary.location());
        }
        return unary;
    }

    private Expression foldBinary(Binary binary) {
        if (!(binary.left() instanceof Literal left)
                || !(binary.right() instanceof Literal right)) {
            return binary;
        }
        Object first = left.value();
        Object second = right.value();
        String operator = binary.operator();
        Object result;
        Type resultType;

        if (operator.equals("&&") || operator.equals("||")) {
            boolean firstValue = (Boolean) first;
            boolean secondValue = (Boolean) second;
            result = operator.equals("&&")
                    ? firstValue && secondValue : firstValue || secondValue;
            resultType = Type.BOOL;
        } else if (operator.equals("==") || operator.equals("!=")) {
            boolean equal = first instanceof Number && second instanceof Number
                    ? Double.compare(((Number) first).doubleValue(),
                            ((Number) second).doubleValue()) == 0
                    : Objects.equals(first, second);
            result = operator.equals("==") ? equal : !equal;
            resultType = Type.BOOL;
        } else if (operator.equals("<") || operator.equals("<=")
                || operator.equals(">") || operator.equals(">=")) {
            int comparison = first instanceof Character
                    ? Character.compare((Character) first, (Character) second)
                    : Double.compare(((Number) first).doubleValue(),
                            ((Number) second).doubleValue());
            result = switch (operator) {
                case "<" -> comparison < 0;
                case "<=" -> comparison <= 0;
                case ">" -> comparison > 0;
                default -> comparison >= 0;
            };
            resultType = Type.BOOL;
        } else if (left.type() == Type.INT && right.type() == Type.INT) {
            int firstValue = (Integer) first;
            int secondValue = (Integer) second;
            if ((operator.equals("/") || operator.equals("%")) && secondValue == 0) {
                return binary;
            }
            result = switch (operator) {
                case "+" -> firstValue + secondValue;
                case "-" -> firstValue - secondValue;
                case "*" -> firstValue * secondValue;
                case "/" -> firstValue / secondValue;
                case "%" -> firstValue % secondValue;
                default -> throw new IllegalStateException("unknown integer operator");
            };
            resultType = Type.INT;
        } else {
            double firstValue = ((Number) first).doubleValue();
            double secondValue = ((Number) second).doubleValue();
            if ((operator.equals("/") || operator.equals("%")) && secondValue == 0.0) {
                return binary;
            }
            result = switch (operator) {
                case "+" -> firstValue + secondValue;
                case "-" -> firstValue - secondValue;
                case "*" -> firstValue * secondValue;
                case "/" -> firstValue / secondValue;
                case "%" -> firstValue % secondValue;
                default -> throw new IllegalStateException("unknown floating-point operator");
            };
            resultType = Type.FLOAT;
        }
        return new Literal(result, resultType, binary.location());
    }
}
