package ast;

public interface NullFinderVisitor<C, T> {
    T visit(C context, CompilationUnit c);
    T visit(C context, Class c);
    T visit(C context, Method m);
}
