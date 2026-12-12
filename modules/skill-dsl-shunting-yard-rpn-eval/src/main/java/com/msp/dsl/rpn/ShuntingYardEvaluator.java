package com.msp.dsl.rpn;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.DoubleUnaryOperator;

/**
 * Dijkstra Shunting-Yard infix-to-RPN (Reverse Polish Notation) converter and stack evaluator.
 *
 * <p>Supports {@code +}, {@code -}, {@code *}, {@code /}, {@code %}, right-associative {@code ^},
 * unary minus, parentheses, variables, and built-in math functions ({@code sin}, {@code cos},
 * {@code sqrt}, {@code abs}) plus custom unary functions.</p>
 */
public final class ShuntingYardEvaluator {

    private static final ShuntingYardEvaluator DEFAULT = new ShuntingYardEvaluator();

    private final Map<String, DoubleUnaryOperator> functions = new HashMap<>();

    public ShuntingYardEvaluator() {
        functions.put("sin", Math::sin);
        functions.put("cos", Math::cos);
        functions.put("sqrt", v -> {
            if (v < 0.0) {
                throw new RpnException("sqrt domain error: negative value " + v);
            }
            return Math.sqrt(v);
        });
        functions.put("abs", Math::abs);
    }

    public ShuntingYardEvaluator registerFunction(String name, DoubleUnaryOperator fn) {
        Objects.requireNonNull(name, "Function name must not be null");
        Objects.requireNonNull(fn, "Function implementation must not be null");
        if (name.isBlank()) {
            throw new RpnException("Function name must not be blank");
        }
        functions.put(name, fn);
        return this;
    }

    public static List<String> toRpnDefault(String infix) {
        return DEFAULT.toRpn(infix);
    }

    public static double evalDefault(String infix) {
        return DEFAULT.evaluate(infix, Map.of());
    }

    public static double evalDefault(String infix, Map<String, ? extends Number> variables) {
        return DEFAULT.evaluate(infix, variables);
    }

    /**
     * Converts an infix mathematical expression to a list of RPN token strings.
     */
    public List<String> toRpn(String infix) {
        List<RpnToken> rpnTokens = toRpnTokens(infix);
        List<String> result = new ArrayList<>(rpnTokens.size());
        for (RpnToken token : rpnTokens) {
            result.add(token.text());
        }
        return Collections.unmodifiableList(result);
    }

    /**
     * Converts an infix mathematical expression to a list of typed RPN tokens.
     */
    public List<RpnToken> toRpnTokens(String infix) {
        List<RpnToken> tokens = tokenize(infix);
        List<RpnToken> output = new ArrayList<>(tokens.size());
        Deque<RpnToken> opStack = new ArrayDeque<>();

        for (RpnToken token : tokens) {
            switch (token.type()) {
                case NUMBER, VARIABLE -> output.add(token);
                case FUNCTION -> opStack.push(token);
                case UNARY_MINUS -> opStack.push(token);
                case OPERATOR -> {
                    int prec = precedence(token);
                    boolean rightAssoc = isRightAssociative(token);
                    while (!opStack.isEmpty()) {
                        RpnToken top = opStack.peek();
                        if (top.type() == RpnToken.Type.LPAREN) {
                            break;
                        }
                        if (top.type() == RpnToken.Type.FUNCTION) {
                            output.add(opStack.pop());
                            continue;
                        }
                        int topPrec = precedence(top);
                        if ((!rightAssoc && topPrec >= prec) || (rightAssoc && topPrec > prec)) {
                            output.add(opStack.pop());
                        } else {
                            break;
                        }
                    }
                    opStack.push(token);
                }
                case LPAREN -> opStack.push(token);
                case RPAREN -> {
                    boolean foundLeft = false;
                    while (!opStack.isEmpty()) {
                        RpnToken top = opStack.pop();
                        if (top.type() == RpnToken.Type.LPAREN) {
                            foundLeft = true;
                            break;
                        }
                        output.add(top);
                    }
                    if (!foundLeft) {
                        throw new RpnException("Mismatched closing parenthesis ')'");
                    }
                    if (!opStack.isEmpty() && opStack.peek().type() == RpnToken.Type.FUNCTION) {
                        output.add(opStack.pop());
                    }
                }
            }
        }

        while (!opStack.isEmpty()) {
            RpnToken top = opStack.pop();
            if (top.type() == RpnToken.Type.LPAREN || top.type() == RpnToken.Type.RPAREN) {
                throw new RpnException("Mismatched opening parenthesis '('");
            }
            output.add(top);
        }

        return Collections.unmodifiableList(output);
    }

    public double evaluate(String infix) {
        return evaluate(infix, Map.of());
    }

    public double evaluate(String infix, Map<String, ? extends Number> variables) {
        List<RpnToken> rpn = toRpnTokens(infix);
        return evaluateRpn(rpn, variables);
    }

    public double evaluateRpn(List<RpnToken> rpn, Map<String, ? extends Number> variables) {
        Objects.requireNonNull(rpn, "rpn tokens must not be null");
        if (rpn.isEmpty()) {
            throw new RpnException("RPN token list must not be empty");
        }
        Map<String, ? extends Number> vars = variables == null ? Map.of() : variables;
        Deque<Double> stack = new ArrayDeque<>();

        for (RpnToken token : rpn) {
            switch (token.type()) {
                case NUMBER -> stack.push(token.numericValue());
                case VARIABLE -> {
                    Number val = vars.get(token.text());
                    if (val == null) {
                        throw new RpnException("Undefined variable: " + token.text());
                    }
                    stack.push(val.doubleValue());
                }
                case UNARY_MINUS -> {
                    if (stack.isEmpty()) {
                        throw new RpnException("Insufficient operands for unary minus");
                    }
                    stack.push(-stack.pop());
                }
                case FUNCTION -> {
                    if (stack.isEmpty()) {
                        throw new RpnException("Insufficient arguments for function: " + token.text());
                    }
                    DoubleUnaryOperator fn = functions.get(token.text());
                    if (fn == null) {
                        throw new RpnException("Unknown function: " + token.text());
                    }
                    stack.push(fn.applyAsDouble(stack.pop()));
                }
                case OPERATOR -> {
                    if (stack.size() < 2) {
                        throw new RpnException("Insufficient operands for operator: " + token.text());
                    }
                    double right = stack.pop();
                    double left = stack.pop();
                    stack.push(applyBinary(token.text(), left, right));
                }
                default -> throw new RpnException("Unexpected token in RPN: " + token.text());
            }
        }

        if (stack.size() != 1) {
            throw new RpnException("Invalid expression: leftover values on evaluation stack (" + stack.size() + ")");
        }
        return stack.pop();
    }

    private double applyBinary(String op, double left, double right) {
        return switch (op) {
            case "+" -> left + right;
            case "-" -> left - right;
            case "*" -> left * right;
            case "/" -> {
                if (right == 0.0) {
                    throw new RpnException("Division by zero");
                }
                yield left / right;
            }
            case "%" -> {
                if (right == 0.0) {
                    throw new RpnException("Modulo by zero");
                }
                yield left % right;
            }
            case "^" -> Math.pow(left, right);
            default -> throw new RpnException("Unknown operator: " + op);
        };
    }

    private static int precedence(RpnToken token) {
        if (token.type() == RpnToken.Type.UNARY_MINUS) {
            return 3;
        }
        return switch (token.text()) {
            case "+", "-" -> 1;
            case "*", "/", "%" -> 2;
            case "^" -> 4;
            default -> 0;
        };
    }

    private static boolean isRightAssociative(RpnToken token) {
        return token.type() == RpnToken.Type.UNARY_MINUS || "^".equals(token.text());
    }

    private List<RpnToken> tokenize(String infix) {
        if (infix == null || infix.isBlank()) {
            throw new RpnException("Expression must not be null or blank");
        }
        List<RpnToken> tokens = new ArrayList<>();
        int n = infix.length();
        int i = 0;

        while (i < n) {
            char c = infix.charAt(i);
            if (Character.isWhitespace(c)) {
                i++;
                continue;
            }
            if (Character.isDigit(c) || (c == '.' && i + 1 < n && Character.isDigit(infix.charAt(i + 1)))) {
                int start = i;
                boolean seenDot = false;
                while (i < n) {
                    char ch = infix.charAt(i);
                    if (Character.isDigit(ch)) {
                        i++;
                    } else if (ch == '.' && !seenDot) {
                        seenDot = true;
                        i++;
                    } else {
                        break;
                    }
                }
                String raw = infix.substring(start, i);
                try {
                    tokens.add(RpnToken.number(raw, Double.parseDouble(raw)));
                } catch (NumberFormatException e) {
                    throw new RpnException("Invalid number literal: " + raw, e);
                }
                continue;
            }
            if (Character.isLetter(c) || c == '_') {
                int start = i;
                while (i < n && (Character.isLetterOrDigit(infix.charAt(i)) || infix.charAt(i) == '_')) {
                    i++;
                }
                String ident = infix.substring(start, i);
                int lookahead = i;
                while (lookahead < n && Character.isWhitespace(infix.charAt(lookahead))) {
                    lookahead++;
                }
                if (lookahead < n && infix.charAt(lookahead) == '(') {
                    if (!functions.containsKey(ident)) {
                        throw new RpnException("Unknown function: " + ident);
                    }
                    tokens.add(RpnToken.function(ident));
                } else {
                    tokens.add(RpnToken.variable(ident));
                }
                continue;
            }
            if (c == '(') {
                tokens.add(RpnToken.lparen());
                i++;
                continue;
            }
            if (c == ')') {
                tokens.add(RpnToken.rparen());
                i++;
                continue;
            }
            if (c == '+' || c == '-' || c == '*' || c == '/' || c == '%' || c == '^') {
                if (c == '-' && isUnaryPosition(tokens)) {
                    tokens.add(RpnToken.unaryMinus());
                } else {
                    tokens.add(RpnToken.operator(String.valueOf(c)));
                }
                i++;
                continue;
            }
            throw new RpnException("Unexpected character '" + c + "' at index " + i);
        }

        if (tokens.isEmpty()) {
            throw new RpnException("Expression contains no tokens");
        }
        return tokens;
    }

    private static boolean isUnaryPosition(List<RpnToken> tokens) {
        if (tokens.isEmpty()) {
            return true;
        }
        RpnToken.Type prev = tokens.get(tokens.size() - 1).type();
        return prev == RpnToken.Type.OPERATOR
                || prev == RpnToken.Type.UNARY_MINUS
                || prev == RpnToken.Type.LPAREN;
    }
}
