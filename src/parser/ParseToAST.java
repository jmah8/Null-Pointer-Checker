package parser;

import ast.Class;
import ast.CompilationUnit;
import enums.ExpressionType;
import org.antlr.v4.runtime.tree.TerminalNode;

import java.util.*;

public class ParseToAST extends JavaParserBaseVisitor<CompilationUnit>{

    // details the values that class fields have at the moment of instantiation
    // Hashmap<ClassName, HashMap<Set<FieldNames>>, (FieldValue)>>
    // Field value is either "null", "non-null" or a HashMap containing its fieldValues
    //                                               HashMap<Set<String>, String>
    private HashMap<String, HashMap<Set<String>, Object>> classDefaultValueMap = new HashMap<>();

    //object map: maps a set of varName (for aliasing) to a map of field/values (similar to concrete map but this maps the CURRENT values vs. default values) (use a fresh one PER method)
    // it's an object because an object's fields can be either a primitive or an object (which means it has to be a HashMap as we need to keep track of its values as well)
    private HashMap<Set<String>, Object> objectMap = new HashMap<>(); //where object = HashMap<String, String> or String


    //TODO: program complains when I try to return CompilationUnit instead of Node and idk why cause that's how we/TinyVars did it before
    public CompilationUnit visitCompilationUnit(JavaParser.CompilationUnitContext ctx) {

        List<Class> classes = new ArrayList<>();
        CompilationUnit compilationUnit = new CompilationUnit(classes);
        firstAndSecondRun(ctx);
        return compilationUnit;

    }

    private void firstAndSecondRun(JavaParser.CompilationUnitContext ctx) {

        List<JavaParser.TypeDeclarationContext> typeDeclarations = getTypeDeclarations(ctx);

        List<JavaParser.ClassDeclarationContext> classDeclarations = getClassDeclarations(typeDeclarations);

        firstRun(classDeclarations);

        secondRun(classDeclarations);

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


    // First run will:
    // 1. Loop through every class
    // 2. Populate classDefaultValueMap with fieldNames and values (if instantiated in the field declaration)
    private void firstRun(List<JavaParser.ClassDeclarationContext> classDeclarations){

        populateClassDefaultValueMap(classDeclarations, true);

    }

    // Second run will:
    // 1. Loop through every class
    // 2. Update classDefaultValueMap with field values that may have been modified during constructor of the class
    private void secondRun(List<JavaParser.ClassDeclarationContext> classDeclarations){

        populateClassDefaultValueMap(classDeclarations, false);

    }

    // Populates ClassDefaultValueMap with information from Class Fields and Constructors
    // firstOrSecondRun
    // True -> First Run (class fields)
    // False -> Second RUn (class constructors)
    private void populateClassDefaultValueMap (List<JavaParser.ClassDeclarationContext> classDeclarations, Boolean firstOrSecondRun){

        // for every class found:
        // 1. find it's name
        // 2. Add an entry to the ClassDefaultValueMap with it's name as the key and an empty Map
        // 3. Look through it's fields and populate the Values Map
        // 4. Look through it's constructor and populate the Values Map
        for (JavaParser.ClassDeclarationContext classDeclaration : classDeclarations){

            String className = classDeclaration.identifier().getText();

            HashMap<Set<String>, Object> fieldValueMap;

            if (classDefaultValueMap.containsKey(className)) {
                fieldValueMap = classDefaultValueMap.get(className);
            } else {
                fieldValueMap = new HashMap<>();
            }

            classDefaultValueMap.put(className, fieldValueMap);

            JavaParser.ClassBodyContext classBodyContext = classDeclaration.classBody();

            parseClassBody(classBodyContext, className, firstOrSecondRun);

        }
    }

    // Parses through children of ClassBody
    // firstOrSecondRun
    // True -> First Run (class fields)
    // False -> Second Run (class constructors)
    private void parseClassBody(JavaParser.ClassBodyContext ctx, String className, Boolean firstOrSecondRun){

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
                // do nothing - cause it isn't a field declaration
            }

        }

        for(JavaParser.FieldDeclarationContext fieldDeclaration : fieldDeclarations){
            populateClassDefaultFieldsValues(fieldDeclaration, className);
        }
    }

    private void convertClassNamesToHashMap(String className){
        HashMap<Set<String>, Object> fieldValues = classDefaultValueMap.get(className);

//        Map<String, Object> originalMap = new HashMap<>();
//        String json = new Gson().toJson(originalMap);
//        Map<String, Object> mapCopy = new Gson().fromJson(
//                json, new TypeToken<Map<String, Object>>() {}.getType());

        for(Map.Entry<Set<String>, Object> entry : fieldValues.entrySet()){

            Object value = entry.getValue();

            if (value != "null" && value != "non-null"){

                // this means that the class has not been defined by the user (Ex. ArrayList, HashMap, etc)
                // we will treat this as a regular not-null primitive
                Object newValue = "non-null";

                if (classDefaultValueMap.containsKey(value)) {
                    // replace the className (a String placeholder) with the HashMap for the existing entry
                    // clone is necessary to stop conversion at the second level (object as fields)
                    newValue = classDefaultValueMap.get(value).clone();
                }

                entry.setValue(newValue);
            }
        }
//        Iterator<Set<String>> fieldNamesIterator = fieldValues.keySet().iterator();
//        while (fieldNamesIterator.hasNext()) {
//
//            Set<String> fieldNames = fieldNamesIterator.next();
//            Object fieldValue = fieldValues.get(fieldNamesIterator.next());
//
//            // this means that this value maps to another class, so copy over that class's fieldValueMap
//            if (fieldValue != "null" && fieldValue != "non-null") {
//
//                // this means that the class has not been defined by the user (Ex. ArrayList, HashMap, etc)
//                // we will treat this as a regular not-null primitive
//                Object newValue = "non-null";
//
//                if (classDefaultValueMap.containsKey(fieldValue)) {
//                    // replace the className (a String placeholder) with the HashMap for the existing entry
//                    newValue = classDefaultValueMap.get(fieldValue);
//                }
//
//                fieldValues.put(fieldNames, newValue);
//            }
//        }
    }

//    private void parseConstructorDeclarations(List<JavaParser.MemberDeclarationContext> ctx, String className){
//
//        //TODO: note that we're essentially restricting overloaded constructors as we only really expect 1 default state per class
//        List<JavaParser.ConstructorDeclarationContext> constructorDeclarations = new ArrayList<>();
//
//        for(JavaParser.MemberDeclarationContext memberDeclaration : ctx){
//
//            JavaParser.ConstructorDeclarationContext constructorDeclaration = memberDeclaration.constructorDeclaration();
//
//            if (constructorDeclaration != null){
//
//                constructorDeclarations.add(constructorDeclaration);
//
//            } else {
//                // do nothing - cause it isn't a constructor
//            }
//
//        }
//
//        for(JavaParser.ConstructorDeclarationContext constructorDeclaration : constructorDeclarations){
//
//            populateClassDefaultConstructorValues(constructorDeclaration, className);
//
//        }
//    }

    // Goes through all a field of the class and populates the ClassDefaultValueMap
    private void populateClassDefaultFieldsValues (JavaParser.FieldDeclarationContext ctx, String className){

        // TODO: can there be more than 1 variable declarator?
        JavaParser.VariableDeclaratorContext variableDeclarator = ctx.variableDeclarators().variableDeclarator().get(0);
        String fieldName = variableDeclarator.variableDeclaratorId().identifier().getText();

        // check if it's being initialized along with the declaration
        if (variableDeclarator.variableInitializer() != null){

            JavaParser.ExpressionContext expression = variableDeclarator.variableInitializer().expression();
//            String assignedValue = getAssignedValueFromExpression(expression, new HashMap<>(), className);

            // This is the case where a variable is initialized
            // 2 cases:
            // 1. variable is initialized to a new class (creator)
            //     - in this case, value is className
            //     - things like ArrayList, HashMap, HashSet will be treated as primitives on the second run
            //          - we'll see "ArrayList" as a className value, not find it as a className we've seen, and then return a value of "non-null"
            //          - so, we are treating unseen classNames as essentially primitives
            // 2. variable is assigned another existing variable (b=a) or a primitive (primary)
            //     - where assigned value is another existing variable (primary -> identifier)
            //          - 2 cases:
            //                  - where a is a primitive -> add b to its own set that maps to the same value as a ("null || "non-null")
            //                              - need to check value for a
            //                  - where a is an object -> add b to the set that contains a
            //     - where assigned value is a primitive (primary -> literal

            // Figure out if initialization is a creator or a primary
            ExpressionType expressionType = isExpressionPrimaryOrCreator(expression);

            // Case 1: Creator
            if (expressionType == ExpressionType.CREATOR) {

                handleInitializeCreator(expression.creator(), fieldName, className);

            } else if (expressionType == ExpressionType.PRIMARY){

                handleInitializePrimary(expression.primary(), fieldName, className);

            } else {
                // do nothing - it's neither a creator nor a primary
            }

        } else {

            // This is the case where a field is declared but not initialized
            classDefaultValueMap.get(className).put(new HashSet<>(Arrays.asList(fieldName)), "null");
        }
    }

    // Updates classDefaultValueMap for variables instantiated to classNames
    private void handleInitializeCreator(JavaParser.CreatorContext creatorContext, String fieldName, String className){
        String instantiatedClassName = creatorContext.createdName().identifier().get(0).getText();

        HashMap<Set<String>, Object> fieldValueMap = classDefaultValueMap.get(className);
        fieldValueMap.put(new HashSet<>(Arrays.asList(fieldName)), instantiatedClassName);
    }

    // Updates classDefaultValueMap for variables instantiated to either primitives or other variables (either primitive or aliasing)
    private void handleInitializePrimary(JavaParser.PrimaryContext primaryContext, String fieldName, String className){
//        String instantiatedClassName = primaryContext.createdName().identifier().get(0).getText();
//
//        HashMap<Set<String>, Object> fieldValueMap = classDefaultValueMap.get(className);
//        fieldValueMap.put(new HashSet<>(Arrays.asList(fieldName)), instantiatedClassName);


        // if we're assigning a literal Ex. 1
        JavaParser.LiteralContext literal = primaryContext.literal();

        // if we're assigning another variable Ex. a variable x that's been passed in to the constructor
        JavaParser.IdentifierContext identifier = primaryContext.identifier();

        if (literal != null) {

            handlePrimaryLiteral(literal, fieldName, className);

        } else if (identifier != null) {

            handlePrimaryIdentifier(identifier, fieldName, className);

        }
    }

    // Updates classDefaultValueMap for variables instantiated to primitives (int a = 1)
    private void handlePrimaryLiteral(JavaParser.LiteralContext literal, String fieldName, String className) {

        HashMap<Set<String>, Object> fieldValues = classDefaultValueMap.get(className);

        // if the NULL_LITERAL() is null, it means the assigned value was NOT null
        if (literal.NULL_LITERAL() == null){
            fieldValues.put(new HashSet<>(Arrays.asList(fieldName)), "non-null");
        } else {
            fieldValues.put(new HashSet<>(Arrays.asList(fieldName)), "null");
        }
    }

    // Updates classDefaultValueMap for variables instantiated to other variables (either primitive or aliasing)
    private void handlePrimaryIdentifier(JavaParser.IdentifierContext identifier, String fieldName, String className) {
        // Ex. a = b
        // here, we check that we've seen b before
        // if we haven't seen b before both in the fields or the parameters, we'll just set a to null as the default state for now
        // TODO: might need to revisit this

        HashMap<Set<String>, Object> fieldValues = classDefaultValueMap.get(className);

        String identifierName = identifier.getText();

        Set<Set<String>> keySets = fieldValues.keySet();
        Set<String> keySet = new HashSet<>();

        for(Set<String> ks : keySets){

            if (ks.contains(identifierName)) {
                keySet = ks;
                break;
            }
        }

        // At this point during the first run, all object values are strings - we haven't converted className strings into
        // <field,value> HashMaps yet

        if (fieldValues.containsKey(keySet)){
            Object ksValue = fieldValues.get(keySet);

            // it is a primitive, so create a new entry with the new variable with the value of what it was assigned
            if (ksValue == "null" || ksValue == "non-null") {
                // look up value for what it points to
                fieldValues.put(new HashSet<>(Arrays.asList(fieldName)), ksValue);
            } else {
                // it is object, means the value was a className -> so we add our variable to the set
                keySet.add(fieldName);
            }

        } else {
            //TODO: in this case, we're setting a variable equal to a variable we haven't seen before, so we should log a NPE
        }



    }

    // Checks whether an expression is initalializing a primary (primitive) or creator (object)
    private ExpressionType isExpressionPrimaryOrCreator(JavaParser.ExpressionContext expression){

            // variables or primitives
            JavaParser.PrimaryContext primary = expression.primary();

            // new objects
            JavaParser.CreatorContext creator = expression.creator();

            if (primary != null){
                return ExpressionType.PRIMARY;
            } else if (creator != null) {
                return ExpressionType.CREATOR;
            }

            return ExpressionType.OTHER;
    }

//    // Goes through the constructor of the class and populates the ClassDefaultValueMap
//    private void populateClassDefaultConstructorValues(JavaParser.ConstructorDeclarationContext ctx, String className){
//        //TODO: we consider parameters ONLY as possible things to assign to existing fields, we don't care about typechecking
//        // Therefore, we both assume the parameters are NON-NULL and also that any assignments are of the correct type
//        // Fortunately, some typechecking errors will actually be caught by us in the second run. Ex. if a primitive is assigned to an object variable
//        // and the code later does something like x.y, our objectMap will realize that x's value doesn't lead to
//        // an object (another entry in the ClassDefaultValueMap) when we look for what y is but rather is just "null" or "non-null", in those cases we can
//        // determine that an error is likely to happen
//
//        HashMap<String, String> parameterNamesToType = getParametersForConstructor(ctx.formalParameters());
//
//        //Any variable that is NOT declared by the fields already inside the constructor will be ignored as they aren't part of an
//        // objects default state. Those variables will be checked for in our second run as well.
//
//        // Additionally, anything that's declared inside a method will be listed as a "localVariableDeclaration" under blockStatement
//        // Whereas assignments to fields will show up as a "statement"
//
//        JavaParser.BlockContext block = ctx.block();
//        List<JavaParser.BlockStatementContext> blockStatements = block.blockStatement();
//
//        for(JavaParser.BlockStatementContext blockStatement : blockStatements){
//
//            JavaParser.StatementContext statement = blockStatement.statement();
//
//            // As mentioned before, things like declaration + assignment will not be found as a statement
//            if (statement != null){
//                List<JavaParser.ExpressionContext> expressions = statement.expression();
//
//                //TODO: AFAIK statements only have 1 expressions, but this might not always be true
//                for(JavaParser.ExpressionContext expression : expressions){
//
//                    // Might be a redundant check
//                    TerminalNode checkAssign = expression.ASSIGN();
//
//                    String equalsSign = "=";
//
//                    // This means that it's an assignment expression and there will be two child expressions
//                    // one that specifies the variable before the equals and one after
//                    // Ex. x = 2;
//                    if (checkAssign != null && equalsSign.equals(checkAssign.getText())){
//
//                        List<JavaParser.ExpressionContext> childExpressions = expression.expression();
//
//                        // Ensure that there's only 2 children
//                        if (childExpressions.size() == 2){
//                            String variableName = getVariableNameFromExpression(childExpressions.get(0));
//                            String assignment = getAssignedValueFromExpression(childExpressions.get(1), parameterNamesToType, className);
//
//
//
//                            HashMap<Set<String>, Object> defaultFieldValuesForClass = classDefaultValueMap.get(className);
//
//                            if (defaultFieldValuesForClass.containsKey(variableName)){
//                                classDefaultValueMap.get(className).put(variableName, assignment);
//                            } else {
//                                System.out.println("variable " + variableName + " tried to be initialized before it's been declared");
//                            }
//                        }
//                    }
//
//                }
//            }
//
//        }
//
//    }

    // Returns a Map of the varNames of parameters passed into a constructor mapped to their value
    // if it's an object, value will be the className
    // if it's a primitive, value will be "non-null"
    public HashMap<String, String> getParametersForConstructor(JavaParser.FormalParametersContext ctx){

        JavaParser.FormalParameterListContext parameters = ctx.formalParameterList();

        HashMap<String, String> parameterNamesToType = new HashMap<>();

        if (parameters != null){
            List<JavaParser.FormalParameterContext> parametersList = parameters.formalParameter();

            for(JavaParser.FormalParameterContext parameter : parametersList){

                // get the type of the parameter
                JavaParser.TypeTypeContext typeContext = parameter.typeType();

                JavaParser.ClassOrInterfaceTypeContext classOrInterfaceTypeContext = typeContext.classOrInterfaceType();
                JavaParser.PrimitiveTypeContext primitiveTypeContext = typeContext.primitiveType();

                String typeName;

                // if it's of type object, get the className
                if (classOrInterfaceTypeContext != null){
                    typeName = classOrInterfaceTypeContext.identifier().get(0).getText();
                } else if (primitiveTypeContext != null){
                    // if it's of type primitive, just say that it's non-null
                    typeName = "non-null";
                } else {
                    typeName = "non-null";
                }

                String variableName = parameter.variableDeclaratorId().identifier().getText();

                parameterNamesToType.put(variableName, typeName);
            }
        }

        return parameterNamesToType;
    }

    // Returns the identifier name when given an expression
    // Used for field assignments in constructors
    public String getVariableNameFromExpression(JavaParser.ExpressionContext expression){

        JavaParser.PrimaryContext primary = expression.primary();

        return primary.identifier().getText();
    }

    // Returns a string of either "null", "non-null", or a className if it's an object
//    public String getAssignedValueFromExpression(JavaParser.ExpressionContext expression, HashMap<String,String> constructorParameters, String className){
//
//        if (expression != null){
//
//            // variables or primitives
//            JavaParser.PrimaryContext primary = expression.primary();
//
//            // new objects
//            JavaParser.CreatorContext creator = expression.creator();
//
//            if (primary != null){
//
//                // if we're assigning a literal Ex. 1
//                JavaParser.LiteralContext literal = primary.literal();
//
//                // if we're assigning another variable Ex. a variable x that's been passed in to the constructor
//                JavaParser.IdentifierContext identifier = primary.identifier();
//
//                if (literal != null){
//                    // if the NULL_LITERAL() is null, it means the assigned value was NOT null
//                    if (literal.NULL_LITERAL() == null){
//                        return "non-null";
//                    } else {
//                        return "null";
//                    }
//                } else if (identifier != null){
//                    // Ex. a = b
//                    // here, we check that we've seen b before
//                    // if we haven't seen b before both in the fields or the parameters, we'll just set a to null as the default state for now
//                    // TODO: might need to revisit this
//
//                    HashMap<Set<String>, Object> classValuesSoFar = classDefaultValueMap.get(className);
//
//                    String identifierName = identifier.getText();
//
//                    Set<Set<String>> keySets = classValuesSoFar.keySet();
//
//                    for(Set<String> ks : keySets){
//
//                        if (ks.contains(identifierName)) {
//                            ks.add(varName);
//                        }
//
//                    }
//                    // we importantly check parameters first in case a parameter name matches a current field name
//                    // if we checked the other way around, we'd be setting the field's value to what it currently is
//                    if (constructorParameters.containsKey(identifierName)) {
//
//                        // if it's in the parameter list, we use whatever type/value the parameter is
//                        // if it's an object, the parameter map will hold it's className
//                        // if it's a primitive, the parameter map will hold "non-null";
//                        return constructorParameters.get(identifierName);
//
//                    } else if (classValuesSoFar.containsKey(identifierName)){
//
//                        // if we've seen it before, then return the value it has
//                        return classValuesSoFar.get(identifierName);
//
//                    }else {
//
//                        // if it's neither been seen before nor passed in, then we return null
//                        return "null";
//                    }
//
//                }
//
//
//            } else if (creator != null){
//
//                String instantiatedClassName = creator.createdName().identifier().get(0).getText();
//                return instantiatedClassName;
//            }
//
//        }
//        return null;
//    }

    // Third run will:
    // 1. Loop through every class
    // 2. Loop through every method
    // 3. Loop through every statement
    // 4. Update objectMap accordingly
    private void thirdRun(JavaParser.CompilationUnitContext ctx) {

    }


}
