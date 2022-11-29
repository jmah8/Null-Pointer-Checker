package ast.evaluator;

import ast.Class;
import ast.CompilationUnit;
import ast.Method;
import ast.NullFinderVisitor;

public class Evaluator implements NullFinderVisitor<StringBuilder, String> {


    @Override
    public String visit(StringBuilder context, CompilationUnit c) {
        return null;
    }

    @Override
    public String visit(StringBuilder context, Class c) {
        return null;
    }

    @Override
    public String visit(StringBuilder context, Method m) {
        return null;
    }
}
