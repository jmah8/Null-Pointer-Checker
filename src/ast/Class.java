package ast;

import java.util.List;

public class Class extends Structure {

    private final List<Method> methods;

    public Class(List<Method> methods){
        this.methods = methods;
    }

    public List<Method> getMethods(){
        return this.methods;
    }

    @Override
    public <C, T> T accept(C context, NullFinderVisitor<C, T> v) {
        return v.visit(context, this);
    }
}
