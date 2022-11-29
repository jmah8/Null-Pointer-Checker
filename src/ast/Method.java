package ast;

public class Method extends Structure {


    @Override
    public <C, T> T accept(C context, NullFinderVisitor<C, T> v) {
        return v.visit(context, this);
    }
}
