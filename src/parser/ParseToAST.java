package parser;

import ast.Class;
import ast.CompilationUnit;
import org.antlr.v4.runtime.tree.TerminalNode;
import org.w3c.dom.Node;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

public class ParseToAST extends JavaParserBaseVisitor<Node>{

    // details the values that class fields have at the moment of instantiation
    // Hashmap<ClassName, HashMap<FieldName, FieldValue>>
    private HashMap<String, HashMap<String, String>> classDefaultValueMap = new HashMap<>();

    // keeps track of initialized/declared variables within individual methods (use PER method)
    // Might not need this if we can just use objectMap
    // private HashMap<String, String> variableValueMap = new HashMap<>(); //string = "null" or "not null"

    //object map: maps varName to a map of field/values (similar to concrete map but this maps the CURRENT values vs. default values) (use a fresh one PER method)
    // it's an object because an object's fields can be either a primitive or an object (which means it has to be a HashMap as we need to keep track of its values as well)
    private HashMap<String, Object> objectMap = new HashMap<>(); //where object = HashMap<String, String> or String

    // alias map: maps varName to varName and will keep track of which variables reference others so we can track changes through references
    private HashMap<String, String> aliasMap = new HashMap<>();


    //TODO: program complains when I try to return CompilationUnit instead of Node and idk why cause that's how we/TinyVars did it before
    public Node visitCompilationUnit(JavaParser.CompilationUnitContext ctx) {

        List<Class> classes = new ArrayList<>();
        CompilationUnit compilationUnit = new CompilationUnit(classes);
        firstRun(ctx);
        return null;
    }

    // First run will:
    // 1. Visit every class
    // 2. Visit all fields and constructors in each class
    // 3. Populate ClassDefaultValueMap
    private void firstRun(JavaParser.CompilationUnitContext ctx) {

        List<JavaParser.TypeDeclarationContext> typeDeclarations = getTypeDeclarations(ctx);

        List<JavaParser.ClassDeclarationContext> classDeclarations = getClassDeclarations(typeDeclarations);

        populateClassDefaultValueMap(classDeclarations);

        int x =2;

    }

    // Returns typeDeclarationContexts given a CompilationUnitContext
    private List<JavaParser.TypeDeclarationContext> getTypeDeclarations (JavaParser.CompilationUnitContext ctx){

        List<JavaParser.TypeDeclarationContext> typeDeclarations = ctx.typeDeclaration();
        return typeDeclarations;

    }

    // Returns a list of ClassDeclarationContexts given a list of TypeDeclarationContexts
    private List<JavaParser.ClassDeclarationContext> getClassDeclarations (List<JavaParser.TypeDeclarationContext> typeDeclarations){

        List<JavaParser.ClassDeclarationContext> classDeclarations = new ArrayList<>();

        for(JavaParser.TypeDeclarationContext typeDeclaration : typeDeclarations){
            classDeclarations.add(typeDeclaration.classDeclaration());
        }

        return classDeclarations;
    }

    // Populates ClassDefaultValueMap with information from Class Fields and Constructors
    private void populateClassDefaultValueMap (List<JavaParser.ClassDeclarationContext> classDeclarations){

        // for every class found:
        // 1. find it's name
        // 2. Add an entry to the ClassDefaultValueMap with it's name as the key and an empty Map
        // 3. Look through it's fields and populate the Values Map
        // 4. Look through it's constructor and populate the Values Map
        for (JavaParser.ClassDeclarationContext classDeclaration : classDeclarations){

            String className = classDeclaration.identifier().getText();

            classDefaultValueMap.put(className, new HashMap<>());

            JavaParser.ClassBodyContext classBodyContext = classDeclaration.classBody();

            parseClassBody(classBodyContext, className);

        }
    }

    // Parses through children of ClassBody
    private void parseClassBody(JavaParser.ClassBodyContext ctx, String className){

        // AFAIK, classBody contains multiple classBodyDeclarations
        // each classBodyDeclaration contains one memberDeclaration (along with other things like modifiers)
        // each memberDeclaration contains one childCeclaration which is either a fieldDeclaration or a constructor declaration or a method declaration)
        // we won't worry about method declarations in the first run

        List<JavaParser.ClassBodyDeclarationContext> classBodyDeclarations = ctx.classBodyDeclaration();
        List<JavaParser.MemberDeclarationContext> memberDeclarations =  new ArrayList<>();

        for(JavaParser.ClassBodyDeclarationContext classBodyDeclaration : classBodyDeclarations){
            memberDeclarations.add(classBodyDeclaration.memberDeclaration());
        }

        parseMemberDeclarations(memberDeclarations, className);
    }

    private void parseMemberDeclarations(List<JavaParser.MemberDeclarationContext> ctx, String className){

        List<JavaParser.FieldDeclarationContext> fieldDeclarations = new ArrayList<>();

        //TODO: note that we're essentially restricting overloaded constructors as we only really expect 1 default state per class
        List<JavaParser.ConstructorDeclarationContext> constructorDeclarations = new ArrayList<>();

        for(JavaParser.MemberDeclarationContext memberDeclaration : ctx){

            JavaParser.FieldDeclarationContext fieldDeclaration = memberDeclaration.fieldDeclaration();
            JavaParser.ConstructorDeclarationContext constructorDeclaration = memberDeclaration.constructorDeclaration();

            if (fieldDeclaration != null){

                fieldDeclarations.add(fieldDeclaration);

            } else if (constructorDeclaration != null){

                constructorDeclarations.add(constructorDeclaration);

            } else {
                // do nothing - cause it isn't a field declaration or a constructor
            }

        }

        for(JavaParser.FieldDeclarationContext fieldDeclaration : fieldDeclarations){
            populateClassDefaultFieldsValues(fieldDeclaration, className);
        }

        for(JavaParser.ConstructorDeclarationContext constructorDeclaration : constructorDeclarations){
            populateClassDefaultConstructorValues(constructorDeclaration, className);
        }
    }

    // Goes through all a field of the class and populates the ClassDefaultValueMap
    private void populateClassDefaultFieldsValues (JavaParser.FieldDeclarationContext ctx, String className){

        // TODO: can there be more than 1 variable declarator?
        JavaParser.VariableDeclaratorContext variableDeclarator = ctx.variableDeclarators().variableDeclarator().get(0);
        String fieldName = variableDeclarator.variableDeclaratorId().identifier().getText();

        // check if it's being initialized along with the declaration
        if (variableDeclarator.variableInitializer() != null){
            String assignedValue = getAssignedValueFromExpression(variableDeclarator.variableInitializer().expression(), new ArrayList<>(), className);

            classDefaultValueMap.get(className).put(fieldName, assignedValue);
        } else {

            classDefaultValueMap.get(className).put(fieldName, "null");
        }
    }

    // Goes through the constructor of the class and populates the ClassDefaultValueMap
    private void populateClassDefaultConstructorValues(JavaParser.ConstructorDeclarationContext ctx, String className){
        //TODO: we consider parameters ONLY as possible things to assign to existing fields, we don't care about typechecking
        // Therefore, we both assume the parameters are NON-NULL and also that any assignments are of the correct type
        // Fortunately, some typechecking errors will actually be caught by us in the second run. Ex. if a primitive is assigned to an object variable
        // and the code later does something like x.y, our objectMap will realize that x's value doesn't lead to
        // an object (another entry in the ClassDefaultValueMap) when we look for what y is but rather is just "null" or "non-null", in those cases we can
        // determine that an error is likely to happen

        List<String> parameterNames = getParametersForConstructor(ctx.formalParameters());

        //Any variable that is NOT declared by the fields already inside the constructor will be ignored as they aren't part of an
        // objects default state. Those variables will be checked for in our second run as well.

        // Additionally, anything that's declared inside a method will be listed as a "localVariableDeclaration" under blockStatement
        // Whereas assignments to fields will show up as a "statement"

        JavaParser.BlockContext block = ctx.block();
        List<JavaParser.BlockStatementContext> blockStatements = block.blockStatement();

        for(JavaParser.BlockStatementContext blockStatement : blockStatements){

            JavaParser.StatementContext statement = blockStatement.statement();

            // As mentioned before, things like declaration + assignment will not be found as a statement
            if (statement != null){
                List<JavaParser.ExpressionContext> expressions = statement.expression();

                //TODO: AFAIK statements only have 1 expressions, but this might not always be true
                for(JavaParser.ExpressionContext expression : expressions){

                    // Might be a redundant check
                    TerminalNode checkAssign = expression.ASSIGN();

                    String equalsSign = "=";

                    // This means that it's an assignment expression and there will be two child expressions
                    // one that specifies the variable before the equals and one after
                    // Ex. x = 2;
                    if (checkAssign != null && equalsSign.equals(checkAssign.getText())){

                        List<JavaParser.ExpressionContext> childExpressions = expression.expression();

                        // Ensure that there's only 2 children
                        if (childExpressions.size() == 2){
                            String variableName = getVariableNameFromExpression(childExpressions.get(0));
                            String assignment = getAssignedValueFromExpression(childExpressions.get(1), parameterNames, className);



                            HashMap<String, String> defaultFieldValuesForClass = classDefaultValueMap.get(className);

                            if (defaultFieldValuesForClass.containsKey(variableName)){
                                classDefaultValueMap.get(className).put(variableName, assignment);
                            } else {
                                System.out.println("variable " + variableName + " tried to be initialized before it's been declared");
                            }
                        }
                    }

                }
            }

        }

    }

    // Returns a list of the names of parameters passed into a constructor
    public List<String> getParametersForConstructor(JavaParser.FormalParametersContext ctx){

        JavaParser.FormalParameterListContext parameters = ctx.formalParameterList();

        List<String> parameterNames = new ArrayList<>();

        if (parameters != null){
            List<JavaParser.FormalParameterContext> parametersList = parameters.formalParameter();

            for(JavaParser.FormalParameterContext parameter : parametersList){
                parameterNames.add(parameter.variableDeclaratorId().identifier().getText());
            }
        }

        return parameterNames;
    }

    // Returns the identifier name when given an expression
    // Used for field assignments in constructors
    public String getVariableNameFromExpression(JavaParser.ExpressionContext expression){

        JavaParser.PrimaryContext primary = expression.primary();

        return primary.identifier().getText();
    }

    // Returns a string of either "null", "non-null", or a className if it's an object
    public String getAssignedValueFromExpression(JavaParser.ExpressionContext expression, List<String> constructorParameters, String className){

        if (expression != null){

            // variables or primitives
            JavaParser.PrimaryContext primary = expression.primary();

            // new objects
            JavaParser.CreatorContext creator = expression.creator();

            if (primary != null){

                // if we're assigning a literal Ex. 1
                JavaParser.LiteralContext literal = primary.literal();

                // if we're assigning another variable Ex. a variable x that's been passed in to the constructor
                JavaParser.IdentifierContext identifier = primary.identifier();

                if (literal != null){
                    // if the NULL_LITERAL() is null, it means the assigned value was NOT null
                    if (literal.NULL_LITERAL() == null){
                        return "non-null";
                    } else {
                        return "null";
                    }
                } else if (identifier != null){
                    // Ex. a = b
                    // here, we check that we've seen b before
                    // if we haven't seen b before both in the fields or the parameters, we'll just set a to null as the default state for now
                    // TODO: might need to revisit this

                    HashMap<String, String> classValuesSoFar = classDefaultValueMap.get(className);

                    String identifierName = identifier.getText();

                    // we importantly check parameters first in case a parameter name matches a current field name
                    // if we checked the other way around, we'd be setting the field's value to what it currently is
                    if (constructorParameters.contains(identifierName)) {

                        // if it's in the parameter list, we assume it's non-null
                        return "non-null";

                    } else if (classValuesSoFar.containsKey(identifierName)){

                        // if we've seen it before, then return the value it has
                        return classValuesSoFar.get(identifierName);

                    }else {

                        // if it's neither been seen before nor passed in, then we return null
                        return "null";
                    }

                }


            } else if (creator != null){

                String instantiatedClassName = creator.createdName().identifier().get(0).getText();
                return instantiatedClassName;
            }

        }
        return null;
    }

    private void secondRun(JavaParser.CompilationUnitContext ctx) {

    }


}
