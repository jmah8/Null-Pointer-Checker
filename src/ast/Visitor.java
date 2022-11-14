package ast;

public interface Visitor<C, T> {
    T visit(C context, BlockStatement b);
    T visit(C context, Expression e);
    T visit(C context, VariableDeclarator v);
}
