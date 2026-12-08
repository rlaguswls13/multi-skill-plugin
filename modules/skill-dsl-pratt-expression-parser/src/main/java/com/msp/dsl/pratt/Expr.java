package com.msp.dsl.pratt;

import java.util.List;

/**
 * Immutable AST node hierarchy produced by {@link PrattExpressionParser}.
 */
public sealed interface Expr
        permits Expr.Literal, Expr.Variable, Expr.Unary, Expr.Binary, Expr.Call {

    record Literal(Object value) implements Expr {
    }

    record Variable(String name) implements Expr {
    }

    record Unary(String operator, Expr operand) implements Expr {
    }

    record Binary(Expr left, String operator, Expr right) implements Expr {
    }

    record Call(String functionName, List<Expr> arguments) implements Expr {
        public Call {
            arguments = List.copyOf(arguments);
        }
    }
}
