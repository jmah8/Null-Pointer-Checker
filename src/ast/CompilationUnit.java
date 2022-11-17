package ast;


import java.util.List;

public class CompilationUnit extends Node {

    private final List<Class> classes;

    public CompilationUnit(List<Class> classes) {
        this.classes = classes;
    }

    public List<Class> getClasses() {return classes;}

    @Override
    public <C, T> T accept(C context, NullFinderVisitor<C, T> v) {
        return v.visit(context, this);
    }
}
