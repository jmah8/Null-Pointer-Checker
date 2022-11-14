package ast.evaluator;

import ast.BlockStatement;
import ast.Expression;
import ast.VariableDeclarator;
import ast.Visitor;
import parser.JavaParserVisitor;

public class Evaluator implements Visitor<StringBuilder, String> {

    @Override
    public String visit(StringBuilder context, BlockStatement b) {
        return null;
    }

    @Override
    public String visit(StringBuilder context, Expression e) {
        return null;
    }

    @Override
    public String visit(StringBuilder context, VariableDeclarator v) {
        return null;
    }
}
