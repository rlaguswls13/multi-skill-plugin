package com.msp.dsl.pratt;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Extensible Pratt (top-down operator precedence) expression parser and evaluator.
 *
 * <p>Supported features:
 * <ul>
 *   <li>Arithmetic: {@code +}, {@code -}, {@code *}, {@code /}, {@code ^} (right-associative), unary {@code -}, {@code +}</li>
 *   <li>Comparisons: {@code ==}, {@code !=}, {@code <}, {@code <=}, {@code >}, {@code >=}</li>
 *   <li>Boolean logic: {@code &&}, {@code ||} (short-circuit), unary {@code !}</li>
 *   <li>Literals: numbers, booleans ({@code true}, {@code false}), strings ({@code "..."} / {@code '...'})</li>
 *   <li>Variables and custom function calls (built-in {@code max}, {@code min}, {@code abs})</li>
 * </ul>
 */
public class PrattExpressionParser {

    private static final PrattExpressionParser DEFAULT = new PrattExpressionParser();

    private final Map<String, Function<List<Object>, Object>> functions = new ConcurrentHashMap<>();

    public PrattExpressionParser() {
        registerDefaultFunctions();
    }

    private void registerDefaultFunctions() {
        registerFunction("abs", args -> {
            requireArity("abs", args, 1);
            return Math.abs(toDouble(args.get(0)));
        });
        registerFunction("min", args -> {
            requireMinArity("min", args, 2);
            double result = toDouble(args.get(0));
            for (int i = 1; i < args.size(); i++) {
                result = Math.min(result, toDouble(args.get(i)));
            }
            return result;
        });
        registerFunction("max", args -> {
            requireMinArity("max", args, 2);
            double result = toDouble(args.get(0));
            for (int i = 1; i < args.size(); i++) {
                result = Math.max(result, toDouble(args.get(i)));
            }
            return result;
        });
    }

    /**
     * Registers or overrides a custom function callable inside expressions.
     */
    public PrattExpressionParser registerFunction(String name, Function<List<Object>, Object> function) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Function name must not be blank");
        }
        Objects.requireNonNull(function, "Function implementation must not be null");
        functions.put(name, function);
        return this;
    }

    /**
     * Parses the expression string into an immutable {@link Expr} AST.
     */
    public Expr parse(String expression) {
        if (expression == null || expression.isBlank()) {
            throw new ExpressionException("Expression must not be null or blank", 0);
        }
        List<Token> tokens = tokenize(expression);
        ParserState state = new ParserState(tokens);
        Expr expr = state.parseExpression(0);
        if (state.peek().type() != TokenType.EOF) {
            throw new ExpressionException(
                    "Unexpected token '" + state.peek().text() + "'", state.peek().position());
        }
        return expr;
    }

    /**
     * Parses and evaluates an expression with the given variable bindings.
     */
    public Object evaluate(String expression, Map<String, ?> variables) {
        Expr ast = parse(expression);
        return evaluate(ast, variables);
    }

    /**
     * Evaluates a pre-parsed {@link Expr} AST with the given variable bindings.
     */
    public Object evaluate(Expr expr, Map<String, ?> variables) {
        Objects.requireNonNull(expr, "Expr must not be null");
        Map<String, ?> vars = variables == null ? Collections.emptyMap() : variables;
        return evalNode(expr, vars);
    }

    public double evaluateDouble(String expression, Map<String, ?> variables) {
        return toDouble(evaluate(expression, variables));
    }

    public boolean evaluateBoolean(String expression, Map<String, ?> variables) {
        return toBoolean(evaluate(expression, variables));
    }

    public static Expr parseDefault(String expression) {
        return DEFAULT.parse(expression);
    }

    public static Object evalDefault(String expression, Map<String, ?> variables) {
        return DEFAULT.evaluate(expression, variables);
    }

    public static double evalDoubleDefault(String expression, Map<String, ?> variables) {
        return DEFAULT.evaluateDouble(expression, variables);
    }

    public static boolean evalBooleanDefault(String expression, Map<String, ?> variables) {
        return DEFAULT.evaluateBoolean(expression, variables);
    }

    private Object evalNode(Expr node, Map<String, ?> vars) {
        return switch (node) {
            case Expr.Literal lit -> lit.value();
            case Expr.Variable var -> {
                if (!vars.containsKey(var.name())) {
                    throw new ExpressionException("Undefined variable: " + var.name());
                }
                yield vars.get(var.name());
            }
            case Expr.Unary unary -> evalUnary(unary, vars);
            case Expr.Binary binary -> evalBinary(binary, vars);
            case Expr.Call call -> evalCall(call, vars);
        };
    }

    private Object evalUnary(Expr.Unary unary, Map<String, ?> vars) {
        Object operand = evalNode(unary.operand(), vars);
        return switch (unary.operator()) {
            case "-" -> -toDouble(operand);
            case "+" -> toDouble(operand);
            case "!" -> !toBoolean(operand);
            default -> throw new ExpressionException("Unsupported unary operator: " + unary.operator());
        };
    }

    private Object evalBinary(Expr.Binary binary, Map<String, ?> vars) {
        String op = binary.operator();
        // Short-circuit boolean operators
        if ("&&".equals(op)) {
            if (!toBoolean(evalNode(binary.left(), vars))) {
                return Boolean.FALSE;
            }
            return toBoolean(evalNode(binary.right(), vars));
        }
        if ("||".equals(op)) {
            if (toBoolean(evalNode(binary.left(), vars))) {
                return Boolean.TRUE;
            }
            return toBoolean(evalNode(binary.right(), vars));
        }

        Object left = evalNode(binary.left(), vars);
        Object right = evalNode(binary.right(), vars);

        return switch (op) {
            case "+" -> {
                if (left instanceof String || right instanceof String) {
                    yield String.valueOf(left) + right;
                }
                yield toDouble(left) + toDouble(right);
            }
            case "-" -> toDouble(left) - toDouble(right);
            case "*" -> toDouble(left) * toDouble(right);
            case "/" -> {
                double divisor = toDouble(right);
                if (divisor == 0.0) {
                    throw new ExpressionException("Division by zero");
                }
                yield toDouble(left) / divisor;
            }
            case "^" -> Math.pow(toDouble(left), toDouble(right));
            case "==" -> areEqual(left, right);
            case "!=" -> !areEqual(left, right);
            case "<" -> compareValues(left, right) < 0;
            case "<=" -> compareValues(left, right) <= 0;
            case ">" -> compareValues(left, right) > 0;
            case ">=" -> compareValues(left, right) >= 0;
            default -> throw new ExpressionException("Unsupported binary operator: " + op);
        };
    }

    private Object evalCall(Expr.Call call, Map<String, ?> vars) {
        Function<List<Object>, Object> fn = functions.get(call.functionName());
        if (fn == null) {
            throw new ExpressionException("Unknown function: " + call.functionName());
        }
        List<Object> evaluatedArgs = new ArrayList<>(call.arguments().size());
        for (Expr arg : call.arguments()) {
            evaluatedArgs.add(evalNode(arg, vars));
        }
        return fn.apply(evaluatedArgs);
    }

    private static boolean areEqual(Object a, Object b) {
        if (a == b) {
            return true;
        }
        if (a == null || b == null) {
            return false;
        }
        if (a instanceof Number na && b instanceof Number nb) {
            return Double.compare(na.doubleValue(), nb.doubleValue()) == 0;
        }
        return a.equals(b);
    }

    private static int compareValues(Object a, Object b) {
        if (a instanceof Number na && b instanceof Number nb) {
            return Double.compare(na.doubleValue(), nb.doubleValue());
        }
        if (a instanceof String sa && b instanceof String sb) {
            return sa.compareTo(sb);
        }
        throw new ExpressionException(
                "Cannot compare values of types " + typeName(a) + " and " + typeName(b));
    }

    private static double toDouble(Object value) {
        if (value instanceof Number n) {
            return n.doubleValue();
        }
        throw new ExpressionException("Expected numeric value but got: " + typeName(value));
    }

    private static boolean toBoolean(Object value) {
        if (value instanceof Boolean b) {
            return b;
        }
        throw new ExpressionException("Expected boolean value but got: " + typeName(value));
    }

    private static String typeName(Object value) {
        return value == null ? "null" : value.getClass().getSimpleName();
    }

    private static void requireArity(String fn, List<Object> args, int expected) {
        if (args.size() != expected) {
            throw new ExpressionException(
                    "Function '" + fn + "' expects " + expected + " argument(s), got " + args.size());
        }
    }

    private static void requireMinArity(String fn, List<Object> args, int min) {
        if (args.size() < min) {
            throw new ExpressionException(
                    "Function '" + fn + "' expects at least " + min + " argument(s), got " + args.size());
        }
    }

    // ==================== Lexer ====================

    private enum TokenType {
        NUMBER, STRING, BOOLEAN, IDENT,
        PLUS, MINUS, STAR, SLASH, CARET,
        BANG, EQ_EQ, BANG_EQ, LT, LT_EQ, GT, GT_EQ,
        AND_AND, OR_OR,
        LPAREN, RPAREN, COMMA,
        EOF
    }

    private record Token(TokenType type, String text, int position) {
    }

    private static List<Token> tokenize(String input) {
        List<Token> tokens = new ArrayList<>();
        int i = 0;
        int len = input.length();

        while (i < len) {
            char c = input.charAt(i);
            if (Character.isWhitespace(c)) {
                i++;
                continue;
            }
            int start = i;

            // Number literal
            if (Character.isDigit(c) || (c == '.' && i + 1 < len && Character.isDigit(input.charAt(i + 1)))) {
                boolean hasDot = false;
                while (i < len) {
                    char ch = input.charAt(i);
                    if (Character.isDigit(ch)) {
                        i++;
                    } else if (ch == '.' && !hasDot) {
                        hasDot = true;
                        i++;
                    } else {
                        break;
                    }
                }
                tokens.add(new Token(TokenType.NUMBER, input.substring(start, i), start));
                continue;
            }

            // String literal
            if (c == '"' || c == '\'') {
                char quote = c;
                i++;
                StringBuilder sb = new StringBuilder();
                boolean closed = false;
                while (i < len) {
                    char ch = input.charAt(i++);
                    if (ch == '\\' && i < len) {
                        char escaped = input.charAt(i++);
                        switch (escaped) {
                            case 'n' -> sb.append('\n');
                            case 't' -> sb.append('\t');
                            case '\\' -> sb.append('\\');
                            case '"' -> sb.append('"');
                            case '\'' -> sb.append('\'');
                            default -> sb.append(escaped);
                        }
                    } else if (ch == quote) {
                        closed = true;
                        break;
                    } else {
                        sb.append(ch);
                    }
                }
                if (!closed) {
                    throw new ExpressionException("Unterminated string literal", start);
                }
                tokens.add(new Token(TokenType.STRING, sb.toString(), start));
                continue;
            }

            // Identifier or boolean keyword
            if (Character.isLetter(c) || c == '_') {
                while (i < len && (Character.isLetterOrDigit(input.charAt(i)) || input.charAt(i) == '_')) {
                    i++;
                }
                String word = input.substring(start, i);
                if ("true".equals(word) || "false".equals(word)) {
                    tokens.add(new Token(TokenType.BOOLEAN, word, start));
                } else {
                    tokens.add(new Token(TokenType.IDENT, word, start));
                }
                continue;
            }

            // Two-character operators
            if (i + 1 < len) {
                String two = input.substring(i, i + 2);
                TokenType twoType = switch (two) {
                    case "==" -> TokenType.EQ_EQ;
                    case "!=" -> TokenType.BANG_EQ;
                    case "<=" -> TokenType.LT_EQ;
                    case ">=" -> TokenType.GT_EQ;
                    case "&&" -> TokenType.AND_AND;
                    case "||" -> TokenType.OR_OR;
                    default -> null;
                };
                if (twoType != null) {
                    tokens.add(new Token(twoType, two, start));
                    i += 2;
                    continue;
                }
            }

            // Single-character operators and punctuation
            TokenType oneType = switch (c) {
                case '+' -> TokenType.PLUS;
                case '-' -> TokenType.MINUS;
                case '*' -> TokenType.STAR;
                case '/' -> TokenType.SLASH;
                case '^' -> TokenType.CARET;
                case '!' -> TokenType.BANG;
                case '<' -> TokenType.LT;
                case '>' -> TokenType.GT;
                case '(' -> TokenType.LPAREN;
                case ')' -> TokenType.RPAREN;
                case ',' -> TokenType.COMMA;
                default -> throw new ExpressionException("Unexpected character '" + c + "'", start);
            };
            tokens.add(new Token(oneType, String.valueOf(c), start));
            i++;
        }

        tokens.add(new Token(TokenType.EOF, "", len));
        return tokens;
    }

    // ==================== Pratt Parser ====================

    private static final class ParserState {
        private static final int BP_OR = 10;
        private static final int BP_AND = 20;
        private static final int BP_EQUALITY = 30;
        private static final int BP_COMPARISON = 40;
        private static final int BP_ADD = 50;
        private static final int BP_MUL = 60;
        private static final int BP_PREFIX = 65;
        private static final int BP_POW = 70;

        private final List<Token> tokens;
        private int pos = 0;

        ParserState(List<Token> tokens) {
            this.tokens = tokens;
        }

        Token peek() {
            return tokens.get(pos);
        }

        Token consume() {
            return tokens.get(pos++);
        }

        Expr parseExpression(int minPrecedence) {
            Expr left = parsePrefix();

            while (true) {
                Token next = peek();
                int prec = infixPrecedence(next.type());
                if (prec == 0 || prec <= minPrecedence) {
                    break;
                }
                Token op = consume();
                int rightMinPrec = isRightAssociative(op.type()) ? prec - 1 : prec;
                Expr right = parseExpression(rightMinPrec);
                left = new Expr.Binary(left, op.text(), right);
            }
            return left;
        }

        private Expr parsePrefix() {
            Token tok = consume();
            return switch (tok.type()) {
                case NUMBER -> new Expr.Literal(Double.parseDouble(tok.text()));
                case STRING -> new Expr.Literal(tok.text());
                case BOOLEAN -> new Expr.Literal(Boolean.parseBoolean(tok.text()));
                case IDENT -> {
                    if (peek().type() == TokenType.LPAREN) {
                        yield parseCall(tok.text());
                    }
                    yield new Expr.Variable(tok.text());
                }
                case MINUS, PLUS, BANG -> {
                    Expr operand = parseExpression(BP_PREFIX);
                    yield new Expr.Unary(tok.text(), operand);
                }
                case LPAREN -> {
                    Expr inner = parseExpression(0);
                    if (peek().type() != TokenType.RPAREN) {
                        throw new ExpressionException("Expected closing ')'", peek().position());
                    }
                    consume();
                    yield inner;
                }
                default -> throw new ExpressionException(
                        "Unexpected token '" + tok.text() + "' in expression", tok.position());
            };
        }

        private Expr parseCall(String fnName) {
            consume(); // '('
            List<Expr> args = new ArrayList<>();
            if (peek().type() != TokenType.RPAREN) {
                do {
                    args.add(parseExpression(0));
                } while (match(TokenType.COMMA));
            }
            if (peek().type() != TokenType.RPAREN) {
                throw new ExpressionException("Expected ')' after function arguments", peek().position());
            }
            consume(); // ')'
            return new Expr.Call(fnName, args);
        }

        private boolean match(TokenType type) {
            if (peek().type() == type) {
                consume();
                return true;
            }
            return false;
        }

        private static int infixPrecedence(TokenType type) {
            return switch (type) {
                case OR_OR -> BP_OR;
                case AND_AND -> BP_AND;
                case EQ_EQ, BANG_EQ -> BP_EQUALITY;
                case LT, LT_EQ, GT, GT_EQ -> BP_COMPARISON;
                case PLUS, MINUS -> BP_ADD;
                case STAR, SLASH -> BP_MUL;
                case CARET -> BP_POW;
                default -> 0;
            };
        }

        private static boolean isRightAssociative(TokenType type) {
            return type == TokenType.CARET;
        }
    }
}
