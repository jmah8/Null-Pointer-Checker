package parser;

import ast.Class;
import ast.CompilationUnit;
import ast.Node;
import enums.ExpressionType;
import org.antlr.v4.runtime.tree.TerminalNode;

import java.util.*;
// TODO: Error message
// HashMap<int LineNumber, string ErrorMessage>

// first run --> classes and fields
// second run --> constructor and changes
// classDefaultValueMap map<classname, map<set of strings><strings>>
// each time modify, need to clone, modify, replace original
// third run --> need to know fields that a class has
public class ParseToAST extends JavaParserBaseVisitor<Node> {
    // TODO: changes:
    // no longer support aliasing
    // HashMap<String, HashMap<String, String>> classDefaultValueMap = new HashMap<>();
    // Key String is ClassName
    // HashMap<String, String> is <fieldName, fieldValue>
    // fieldValue is either "null", "not-null"
    private HashMap<String, HashMap<String, String>> classDefaultValueMap = new HashMap<>();

    //object map: maps a set of varName (for aliasing) to a map of field/values (similar to concrete map but this maps the CURRENT values vs. default values) (use a fresh one PER method)
    // it's an object because an object's fields can be either a primitive or an object (which means it has to be a HashMap as we need to keep track of its values as well)
    private HashMap<String, String> objectMap = new HashMap<>(); //where object = HashMap<String, String> or String
    private List<HashMap<String, String>> objectMapList = new ArrayList<>(); // For IF branches
    private int currentIdxObjectMapList = 1;
    private Stack<Integer> idxStack = new Stack<>();

    private boolean enterIF = false;
    private boolean enterELSE = false;

    // set of local variable names that were instantiated inside a loop that need to be removed from objectMap after the loop ends
    private HashMap<Integer, HashSet<String>> loopLocalVariables = new HashMap<>();

    private boolean enterBranch = false;

    // tracks the depth of loops to help track local variables inside nested for loops
    private int loopDepth = 0;

    //TODO: program complains when I try to return CompilationUnit instead of Node and idk why cause that's how we/TinyVars did it before
    public CompilationUnit visitCompilationUnit(JavaParser.CompilationUnitContext ctx) {
        idxStack.push(0);
        objectMapList.add(objectMap);

        List<Class> classes = new ArrayList<>();
        CompilationUnit compilationUnit = new CompilationUnit(classes);

        List<JavaParser.TypeDeclarationContext> typeDeclarations = getTypeDeclarations(ctx);

        List<JavaParser.ClassDeclarationContext> classDeclarations = getClassDeclarations(typeDeclarations);


        firstAndSecondRun(ctx);

        thirdRun(classDeclarations);
        int y = 2;
        return compilationUnit;

    }


    private void firstAndSecondRun(JavaParser.CompilationUnitContext ctx) {
        List<JavaParser.TypeDeclarationContext> typeDeclarations = getTypeDeclarations(ctx);
        List<JavaParser.ClassDeclarationContext> classDeclarations = getClassDeclarations(typeDeclarations);
        firstRun(classDeclarations);
        secondRun(classDeclarations);
    }

    // Returns typeDeclarationContexts given a CompilationUnitContext
    private List<JavaParser.TypeDeclarationContext> getTypeDeclarations(JavaParser.CompilationUnitContext ctx) {

        List<JavaParser.TypeDeclarationContext> typeDeclarations = ctx.typeDeclaration();
        return typeDeclarations;

    }

    // Returns a list of ClassDeclarationContexts given a list of TypeDeclarationContexts
    private List<JavaParser.ClassDeclarationContext> getClassDeclarations(List<JavaParser.TypeDeclarationContext> typeDeclarations) {

        List<JavaParser.ClassDeclarationContext> classDeclarations = new ArrayList<>();

        for (JavaParser.TypeDeclarationContext typeDeclaration : typeDeclarations) {
            classDeclarations.add(typeDeclaration.classDeclaration());
        }

        return classDeclarations;

    }


    // First run will:
    // 1. Loop through every class
    // 2. Populate classDefaultValueMap with fieldNames and values (if instantiated in the field declaration)
    private void firstRun(List<JavaParser.ClassDeclarationContext> classDeclarations) {
        populateClassDefaultValueMap(classDeclarations, true);
    }

    // Second run will:
    // 1. Loop through every class
    // 2. Update classDefaultValueMap with field values that may have been modified during constructor of the class
    private void secondRun(List<JavaParser.ClassDeclarationContext> classDeclarations) {
        populateClassDefaultValueMap(classDeclarations, false);
    }

    // Populates ClassDefaultValueMap with information from Class Fields and Constructors
    // firstOrSecondRun
    // True -> First Run (class fields)
    // False -> Second RUn (class constructors)
    private void populateClassDefaultValueMap(List<JavaParser.ClassDeclarationContext> classDeclarations, Boolean firstOrSecondRun) {

        // for every class found:
        // 1. find it's name
        // 2. Add an entry to the ClassDefaultValueMap with it's name as the key and an empty Map
        // 3. Look through it's fields and populate the Values Map
        // 4. Look through it's constructor and populate the Values Map
        for (JavaParser.ClassDeclarationContext classDeclaration : classDeclarations) {

            String className = classDeclaration.identifier().getText();
//            System.out.println("Class Declaration " + className + " at line number: " + classDeclaration.start.getLine());
            HashMap<String, String> fieldNameToFieldValue;
            if (classDefaultValueMap.containsKey(className)) {
                fieldNameToFieldValue = classDefaultValueMap.get(className);
            } else {
                fieldNameToFieldValue = new HashMap<>();
            }
            classDefaultValueMap.put(className, fieldNameToFieldValue);
            JavaParser.ClassBodyContext classBodyContext = classDeclaration.classBody();
            parseClassBody(classBodyContext, className, firstOrSecondRun);
        }
    }

    // Parses through children of ClassBody
    // firstOrSecondRun
    // True -> First Run (class fields)
    // False -> Second Run (class constructors)
    private void parseClassBody(JavaParser.ClassBodyContext ctx, String className, Boolean firstOrSecondRun) {

        // AFAIK, classBody contains multiple classBodyDeclarations
        // each classBodyDeclaration contains one memberDeclaration (along with other things like modifiers)
        // each memberDeclaration contains one childCeclaration which is either a fieldDeclaration or a constructor declaration or a method declaration)
        // we won't worry about method declarations in the first run
        List<JavaParser.ClassBodyDeclarationContext> classBodyDeclarations = ctx.classBodyDeclaration();
        List<JavaParser.MemberDeclarationContext> memberDeclarations = new ArrayList<>();

        for (JavaParser.ClassBodyDeclarationContext classBodyDeclaration : classBodyDeclarations) {
            memberDeclarations.add(classBodyDeclaration.memberDeclaration());
        }

        if (firstOrSecondRun) {
            parseFieldDeclarations(memberDeclarations, className);
        } else {
            parseConstructorDeclarations(memberDeclarations, className);
        }
    }

    private void parseFieldDeclarations(List<JavaParser.MemberDeclarationContext> ctx, String className) {

        List<JavaParser.FieldDeclarationContext> fieldDeclarations = new ArrayList<>();

        for (JavaParser.MemberDeclarationContext memberDeclaration : ctx) {
            JavaParser.FieldDeclarationContext fieldDeclaration = memberDeclaration.fieldDeclaration();
            if (fieldDeclaration != null) {
                fieldDeclarations.add(fieldDeclaration);
            } else {
                // do nothing - cause it isn't a field declaration
            }
        }
        for (JavaParser.FieldDeclarationContext fieldDeclaration : fieldDeclarations) {
            populateClassDefaultFieldsValues(fieldDeclaration, className);
        }
    }

    private void parseConstructorDeclarations(List<JavaParser.MemberDeclarationContext> ctx, String className) {

        //TODO: note that we're essentially restricting overloaded constructors as we only really expect 1 default state per class
        List<JavaParser.ConstructorDeclarationContext> constructorDeclarations = new ArrayList<>();

        for (JavaParser.MemberDeclarationContext memberDeclaration : ctx) {
            JavaParser.ConstructorDeclarationContext constructorDeclaration = memberDeclaration.constructorDeclaration();
            if (constructorDeclaration != null) {
                constructorDeclarations.add(constructorDeclaration);
            } else {
                // do nothing - cause it isn't a constructor
            }
        }

        for (JavaParser.ConstructorDeclarationContext constructorDeclaration : constructorDeclarations) {
            populateClassDefaultConstructorValues(constructorDeclaration, className);
        }
    }

    // Goes through all a field of the class and populates the ClassDefaultValueMap
    private void populateClassDefaultFieldsValues(JavaParser.FieldDeclarationContext ctx, String className) {

        // TODO: can there be more than 1 variable declarator? yes there can
        JavaParser.VariableDeclaratorContext variableDeclarator = ctx.variableDeclarators().variableDeclarator().get(0);
        String fieldName = variableDeclarator.variableDeclaratorId().identifier().getText();

        // check if it's being initialized along with the declaration
        if (variableDeclarator.variableInitializer() != null) {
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
            } else if (expressionType == ExpressionType.PRIMARY) {
                handleInitializePrimary(expression.primary(), fieldName, className);
            } else {
                // do nothing - it's neither a creator nor a primary
            }
        } else {
            // This is the case where a field is declared but not initialized
            classDefaultValueMap.get(className).put(fieldName, "null");
        }
    }

    // Updates classDefaultValueMap for variables instantiated to classNames
    private void handleInitializeCreator(JavaParser.CreatorContext creatorContext, String fieldName, String className) {
        String instantiatedClassName = creatorContext.createdName().identifier().get(0).getText();
        HashMap<String, String> fieldNameToFieldValue = classDefaultValueMap.get(className);
        fieldNameToFieldValue.put(fieldName, instantiatedClassName);
    }

    // Updates classDefaultValueMap for variables instantiated to either primitives or other variables (either primitive or aliasing)
    private void handleInitializePrimary(JavaParser.PrimaryContext primaryContext, String fieldName, String className) {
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

        HashMap<String, String> fieldNameToFieldValue = classDefaultValueMap.get(className);
        // if the NULL_LITERAL() is null, it means the assigned value was NOT null
        if (literal.NULL_LITERAL() == null) {
            fieldNameToFieldValue.put(fieldName, "non-null");
        } else {
            fieldNameToFieldValue.put(fieldName, "null");
        }
    }

    // Updates classDefaultValueMap for variables instantiated to other variables (either primitive or aliasing)
    private void handlePrimaryIdentifier(JavaParser.IdentifierContext identifier, String fieldName, String className) {
        // Ex. a = b
        // here, we check that we've seen b before
        // if we haven't seen b before both in the fields or the parameters, we'll just set a to null as the default state for now
        // TODO: might need to revisit this

        String identifierName = identifier.getText();
        HashMap<String, String> fieldNamesToFieldValues = classDefaultValueMap.get(className);
        String assignmentValue = "null";

        if (fieldNamesToFieldValues.containsKey(identifierName)){
            assignmentValue = fieldNamesToFieldValues.get(identifierName);
        }
        handleAssignment(fieldName, assignmentValue, fieldNamesToFieldValues);
    }

    // Checks whether an expression is initalializing a primary (primitive) or creator (object)
    private ExpressionType isExpressionPrimaryOrCreator(JavaParser.ExpressionContext expression) {

        // variables or primitives
        JavaParser.PrimaryContext primary = expression.primary();

        // new objects
        JavaParser.CreatorContext creator = expression.creator();

        if (primary != null) {
            return ExpressionType.PRIMARY;
        } else if (creator != null) {
            return ExpressionType.CREATOR;
        }

        return ExpressionType.OTHER;
    }

    // Goes through the constructor of the class and populates the ClassDefaultValueMap
    private void populateClassDefaultConstructorValues(JavaParser.ConstructorDeclarationContext ctx, String className) {
        //TODO: we consider parameters ONLY as possible things to assign to existing fields, we don't care about typechecking
        // Therefore, we both assume the parameters are NON-NULL and also that any assignments are of the correct type
        // Fortunately, some typechecking errors will actually be caught by us in the second run. Ex. if a primitive is assigned to an object variable
        // and the code later does something like x.y, our objectMap will realize that x's value doesn't lead to
        // an object (another entry in the ClassDefaultValueMap) when we look for what y is but rather is just "null" or "non-null", in those cases we can
        // determine that an error is likely to happen

        HashMap<String, String> locallyDeclaredVariables = new HashMap<>();
        HashMap<String, String> parameterNamesToType = getParameters(ctx.formalParameters());

        //Any variable that is NOT declared by the fields already inside the constructor will be ignored as they aren't part of an
        // objects default state. Those variables will be checked for in our second run as well.

        // Additionally, anything that's declared inside a method will be listed as a "localVariableDeclaration" under blockStatement
        // Whereas assignments to fields will show up as a "statement"

        JavaParser.BlockContext block = ctx.block();
        List<JavaParser.BlockStatementContext> blockStatements = block.blockStatement();

        for (JavaParser.BlockStatementContext blockStatement : blockStatements) {
            JavaParser.StatementContext statement = blockStatement.statement();
            JavaParser.LocalVariableDeclarationContext localVariableDeclarationContext = blockStatement.localVariableDeclaration();

            if (localVariableDeclarationContext != null){
                JavaParser.VariableDeclaratorsContext variableDeclaratorsContext = localVariableDeclarationContext.variableDeclarators();
                if (variableDeclaratorsContext != null){
                    List<JavaParser.VariableDeclaratorContext> variableDeclaratorContexts = variableDeclaratorsContext.variableDeclarator();
                    if (variableDeclaratorContexts != null){
                        JavaParser.VariableDeclaratorContext variableDeclaratorContext = variableDeclaratorContexts.get(0);
                        // Might be a redundant check
                        TerminalNode checkAssign = variableDeclaratorContext.ASSIGN();
                        String equalsSign = "=";
                        // This means that it's an assignment expression and there will be two child expressions
                        // one that specifies the variable before the equals and one after
                        // Ex. x = 2;
                        if (checkAssign != null && equalsSign.equals(checkAssign.getText())) {
                            String localVariableName = variableDeclaratorContext.variableDeclaratorId().identifier().getText();
                            String assignmentValue = getAssignmentValueFromExpression(variableDeclaratorContext.variableInitializer().expression(), parameterNamesToType, className, locallyDeclaredVariables);
                            locallyDeclaredVariables.put(localVariableName, assignmentValue);
                        }
                    }
                }
            }
            // As mentioned before, things like declaration + assignment (local var decl) will not be found as a statement
            else if (statement != null) {
                List<JavaParser.ExpressionContext> expressions = statement.expression();
                //TODO: AFAIK statements only have 1 expressions, but this might not always be true
                for (JavaParser.ExpressionContext expression : expressions) {
                    // Might be a redundant check
                    TerminalNode checkAssign = expression.ASSIGN();
                    String equalsSign = "=";
                    // This means that it's an assignment expression and there will be two child expressions
                    // one that specifies the variable before the equals and one after
                    // Ex. x = 2;
                    if (checkAssign != null && equalsSign.equals(checkAssign.getText())) {
                        List<JavaParser.ExpressionContext> childExpressions = expression.expression();
                        // Ensure that there's only 2 children
                        if (childExpressions.size() == 2) {
                            String variableName = getVariableNameFromExpression(childExpressions.get(0));
                            String assignmentValue = getAssignmentValueFromExpression(childExpressions.get(1), parameterNamesToType, className, locallyDeclaredVariables);
                            HashMap<String, String> mapToModify;
                            // we are modifying a local variable (which won't be included in the classDefaultValueMap)
                            if (locallyDeclaredVariables.containsKey(variableName)){
                                mapToModify = locallyDeclaredVariables;
                            }
                            // we are modifying a parameter (which won't be included in the classDefaultValueMap)
                            else if (parameterNamesToType.containsKey(variableName)){
                                mapToModify = parameterNamesToType;
                            } else { // we are modifying a variable that will be found in the classDefaultValueMap
                                mapToModify = classDefaultValueMap.get(className);
                            }
                            handleAssignment(variableName, assignmentValue, mapToModify);
                        }
                    }
                }
            } else {
                // what we found is neither a local variable declaration nor a field assignment
            }
        }
    }

    // Returns a Map of the varNames of parameters passed into a constructor mapped to their value
    // value will be "non-null"
    public HashMap<String, String> getParameters(JavaParser.FormalParametersContext ctx) {
        // TODO: deal with duplicate names like setters --> this.x = x where x is passed in as a param
        JavaParser.FormalParameterListContext parameters = ctx.formalParameterList();
        HashMap<String, String> parameterNamesToType = new HashMap<>();
        if (parameters != null) {
            List<JavaParser.FormalParameterContext> parametersList = parameters.formalParameter();
            for (JavaParser.FormalParameterContext parameter : parametersList) {
                String variableName = parameter.variableDeclaratorId().identifier().getText();
                parameterNamesToType.put(variableName, "non-null");
            }
        }
        return parameterNamesToType;
    }

    // Returns the identifier name when given an expression
    // Used for field assignments in constructors
    public String getVariableNameFromExpression(JavaParser.ExpressionContext expression) {
        JavaParser.PrimaryContext primary = expression.primary();
        return primary.identifier().getText();
    }

    // Parameters:
    // expression: is the second half of the assignment expression
    // constructorParameters: HashMap of parameters passed in
    // className: name of the class for which we're modifying the fields
    // Returns the assignment value from expression (if it is x = a, it doesn't return a, it returns the value of a)
    public String getAssignmentValueFromExpression(JavaParser.ExpressionContext expression, HashMap<String, String> parameters, String className, HashMap<String, String> locallyDeclaredVariables) {
        if (expression != null) {
            // variables or primitives
            JavaParser.PrimaryContext primary = expression.primary();
            if (primary != null) {
                // if we're assigning a literal Ex. 1
                JavaParser.LiteralContext literal = primary.literal();
                // if we're assigning another variable Ex. a variable x that's been passed in to the constructor
                JavaParser.IdentifierContext identifier = primary.identifier();
                if (literal != null) {
                    // if the NULL_LITERAL() is null, it means the assigned value was NOT null
                    if (literal.NULL_LITERAL() == null) {
                        return "non-null";
                    } else {
                        return "null";
                    }
                } else if (identifier != null) {
                    // Ex. a = b
                    // here, we check that we've seen b before
                    // if we haven't seen b before both in the fields or the parameters, we'll just set a to null as the default state for now
                    HashMap<String, String> fieldNameToFieldValue = classDefaultValueMap.get(className);
                    String identifierName = identifier.getText();
                    // check locally declared variables
                    if (locallyDeclaredVariables.containsKey(identifierName)){
                        return locallyDeclaredVariables.get(identifierName);
                    }
                    // we importantly check parameters first in case a parameter name matches a current field name
                    // if we checked the other way around, we'd be setting the field's value to what it currently is
                    else if (parameters.containsKey(identifierName)) {
                        // if it's in the parameter list, we use whatever value the parameter is ("non-null"
                        return parameters.get(identifierName);
                    } else if (isAssignmentDeclared(fieldNameToFieldValue, identifierName)) {
                        return fieldNameToFieldValue.get(identifierName);
                    } else {
                        // if it's neither been seen before nor passed in, then we return null
                        return "null";
                    }
                }
            }
        }
        return null;
    }

    // Checks if assignment identifier is a variable we've seen before
    public boolean isAssignmentDeclared(HashMap<String, String> namesToValues, String assignmentName) {
        return namesToValues.containsKey(assignmentName);
    }

    //     Handles the modification of a Map (a class's fieldValue Map or a parameter map) depending on assignments
    public void handleAssignment(String fieldName, String assignmentValue, HashMap<String, String> mapToModify) {
        mapToModify.put(fieldName, assignmentValue);
    }

    // Third run will:
    // 1. Loop through every class
    // 2. Loop through every method
    // 3. Loop through every statement
    // 4. Update objectMap accordingly
    private void thirdRun(List<JavaParser.ClassDeclarationContext> classDeclarations) {
        for (JavaParser.ClassDeclarationContext cd : classDeclarations) {
            cd.accept(this);
            // check if methodDeclaration --> call accept method
        }
    }

    public Class visitClassDeclaration(JavaParser.ClassDeclarationContext ctx) {
        objectMap = null;
        objectMap = classDefaultValueMap.get(ctx.identifier().getText()); // default values of that class
        // for loop
        for (JavaParser.ClassBodyDeclarationContext cd : ctx.classBody().classBodyDeclaration()) {
            cd.accept(this);
        }
        return null;
    }


    public Class visitClassBodyDeclaration(JavaParser.ClassBodyDeclarationContext ctx) {
        if(ctx.memberDeclaration() != null) {
            ctx.memberDeclaration().accept(this);
        }
        return null;
    }

    public Class visitMemberDeclaration(JavaParser.MemberDeclarationContext ctx) {
        if (ctx.methodDeclaration() != null) {
            ctx.methodDeclaration().accept(this);
        }
        return null;
    }

    public Class visitMethodDeclaration(JavaParser.MethodDeclarationContext ctx) {
        // formalParameterList --> call helper and put in objectMap
        // checkObjectMap
        HashMap<String, String> parameters = getParameters(ctx.formalParameters());
        // adding parameters + values into objectMap from defaultMap
        for(String key: parameters.keySet()) {
            String keyValue = parameters.get(key);
            objectMap.put(key,keyValue);
        }

        for (JavaParser.BlockStatementContext cd: ctx.methodBody().block().blockStatement()) {
            // local variable declarations
//            if (cd.localVariableDeclaration() != null) {
//                cd.localVariableDeclaration().accept(this);
//            }
//            // assigning values
//            else if (cd.statement() != null) {
//               cd.statement().accept(this);
//            }
            cd.accept(this);
        }
        return null;
    }

    public Class visitBlockStatement(JavaParser.BlockStatementContext ctx) {
        // local variable declarations
        if (ctx.localVariableDeclaration() != null) {
            ctx.localVariableDeclaration().accept(this);
        }
        // assigning values
        else if (ctx.statement() != null) {
            ctx.statement().accept(this);
        }

        return null;
    }

    public Class visitLocalVariableDeclaration(JavaParser.LocalVariableDeclarationContext ctx) {
       int i = ctx.variableDeclarators().variableDeclarator().size() - 1;
       if (ctx.variableDeclarators().variableDeclarator(i).variableInitializer() != null) {
           // check if "NULL_LITERAL", else "not null" or className --> get default values
           // add this value to all declarators
           // check type
           String value = "not-null";
           for (JavaParser.VariableDeclaratorContext cd: ctx.variableDeclarators().variableDeclarator()) {
               objectMap.put(cd.variableDeclaratorId().identifier().getText(), value);

               // if loopDepth > 0, then we are inside a for loop.
               // add any local variables instantiated inside the loop to loopLocalVariables to be removed from objectMap after the loop is finished
               if (loopDepth > 0) {
                   if (!loopLocalVariables.containsKey(loopDepth)) {
                       loopLocalVariables.put(loopDepth, new HashSet<>(Arrays.asList(cd.variableDeclaratorId().identifier().getText())));
                   } else {
                       loopLocalVariables.get(loopDepth).add(cd.variableDeclaratorId().identifier().getText());
                   }
               }
           }
       } else { // no variableInitializer
           for (JavaParser.VariableDeclaratorContext cd: ctx.variableDeclarators().variableDeclarator()) {
               objectMap.put(cd.variableDeclaratorId().identifier().getText(), "null");
           }
       }

        return null;
    }

    public Class visitBlockStatement(JavaParser.BlockStatementContext ctx) {
        if (ctx.statement() != null) {
            ctx.statement().accept(this);
        } else if (ctx.localVariableDeclaration() != null) {
            ctx.localVariableDeclaration().accept(this);
        }
        return null;
    }

    // statements can have expression or parExpression (if/for) AND statement
    public Class visitStatement(JavaParser.StatementContext ctx) {
        if (ctx.block() != null) {
            for (JavaParser.BlockStatementContext b : ctx.block().blockStatement() ) {
                b.accept(this);
            }
        } else if (ctx.parExpression() == null) {
            ctx.statementExpression.accept(this);
        } else if (ctx.parExpression() != null) {
            ctx.parExpression().expression().accept(this); // (x > 2);
        }
        if (ctx.IF() != null) { // IF
            /*
            // original: i = 0          stack = [0]
            if () { // parentI = 0, currentI = 1            stack = [0, 1]

            } else if () {  // parentI = 0; currentI = 2    stack = [0, 2]
                if () {     // parentI = 2; currentI = 3    stack = [0, 2, 3]

                } else {    // parentI = 2; currentI = 4;   stack = [0, 2, 4]
                    if () { // parentI = 4; currentI = 5;   stack = [0, 2, 4, 5]

                    }                                       stack = [0, 2, 4]
                }                                           stack = [0, 2]
                x = 2                                       stack = [0, 2]
            } else {                                        stack = [0, 6]

            }
             */

            /*
            if () {
                if () {

                }
            } else {

            }

             */


            // index 0 = original
            // index 1 = if
                    // nested if:  int i = 1
            // index 2 = else
            ctx.parExpression().expression().accept(this);
            if (enterIF) {
                // Make copy of objectMap for IF branches
                HashMap<String, String> copyObjectMap = new HashMap<>();
                copyObjectMap.putAll(getCurrentObjectMap());
                objectMapList.add(copyObjectMap);
                idxStack.push(currentIdxObjectMapList);
                currentIdxObjectMapList++;
                ctx.statement(0).accept(this);
                enterIF = false;
                idxStack.pop();
            }
        }
        if (ctx.ELSE() != null && ctx.statement(1).IF() != null) { // ELSE IF
            ctx.statement(1).accept(this);
        } else if (ctx.ELSE() != null) { // IF
            ctx.parExpression().expression().accept(this);
            if (enterELSE) {
                // Make copy of objectMap for IF branches
                HashMap<String, String> copyObjectMap = new HashMap<>();
                copyObjectMap.putAll(getCurrentObjectMap());
                objectMapList.add(copyObjectMap);
                idxStack.push(currentIdxObjectMapList);
                currentIdxObjectMapList++;
                ctx.statement(1).accept(this);
                enterELSE = false;
                idxStack.pop();
            }
        }
        if (ctx.FOR() != null) { // FOR
            // visit forControl.forInit
            // visit statement
            // clear any local loop variables from objectMap after
            loopDepth += 1;
            ctx.forControl().forInit().localVariableDeclaration().accept(this);
            JavaParser.BlockContext loopBlock = ctx.statement(0).block();

            for (JavaParser.BlockStatementContext cd : loopBlock.blockStatement()) {
                cd.accept(this);
            }

            loopDepth -= 1;
            removeLoopLocalVariables();
        }
        return null;
    }


    // finds the set of variables in loopLocalVariables map at the current depth of loop level (size of the map)
    // and removes those variables from the objectMap as they'd be out of scope after the for loop, also removes that entry from loopLocalVariables
    private void removeLoopLocalVariables() {
        // the loopLocalVariables contains one set of local variables for each loop depth, so the size is the current depth
        int currentDepth = loopLocalVariables.size();

        // grab the set at the current depth
        HashSet<String> variablesToRemove = loopLocalVariables.get(currentDepth);

        // and iterate through it and remove those variables from objectMap
        for (String varName : variablesToRemove) {
            objectMap.remove(varName);
        }

        loopLocalVariables.remove(currentDepth);
    }

    // expressions can have other expressions, methodCall,
    // each expression has at most two expressions inside
    // first expression - check if has expression or has primary --> if have primary, visitPrimary
    // --> if have expression, keep visit expression
    // second expression - check if has expression or has primary
    public Class visitExpression(JavaParser.ExpressionContext ctx) {
        if (ctx.primary() != null) {
            ctx.primary().accept(this);
            return null;
        }
        JavaParser.ExpressionContext lhs = ctx.expression(0);  // w
        JavaParser.ExpressionContext rhs = ctx.expression(1);  // 1 + 2 + x + y

        HashMap<String, String> currentObjectMap = objectMapList.get(idxStack.peek());

        if (ctx.ASSIGN() != null) {
            // Handle w = null
            if (rhs.primary() != null && rhs.primary().literal() != null &&
                    rhs.primary().literal().NULL_LITERAL() != null) {
                currentObjectMap.put(lhs.primary().identifier().getText(), "null");
                return null;
            }
            // TODO: Need to do assignments (a = 1)
            if (currentObjectMap.containsKey(lhs.primary().identifier().getText())) {
                
            }
            if (lhs.primary() != null) {
                lhs.primary().accept(this);
            } else {
                lhs.expression(0).accept(this);
                lhs.expression(1).accept(this);
            }
            if (rhs.primary() != null) {
                rhs.primary().accept(this); // no more expressions on RHS
            } else {
                rhs.expression(0).accept(this);
                rhs.expression(1).accept(this);
            }
        }
        else if (ctx.EQUAL() != null) { // if (x == null) {...}
            String lhsText = lhs.getText().trim();
            String rhsText = rhs.getText().trim();
            if (lhsText.equalsIgnoreCase("null")) {
                if (currentObjectMap.get(rhs.getText()).equalsIgnoreCase("null")) {
                    enterIF = true;
                    enterELSE = false;
                }
            } else if (rhsText.equalsIgnoreCase("null") && currentObjectMap.get(lhs.getText()).equalsIgnoreCase("null")) {
                    enterIF = true;
                    enterELSE = false;

            } else if (!lhsText.equalsIgnoreCase("null") && !rhsText.equalsIgnoreCase("null")) { // if (x == 2)
                enterIF = true;
                enterELSE = true;
            }
            else { // x != null, but condition is x == null
                enterIF = false;
                enterELSE = true;
            }
            // Check the if condition for null pointers
            lhs.accept(this);
            rhs.accept(this);
        } else if (ctx.NOTEQUAL() != null) { // if (x != null)
            String lhsText = lhs.getText().trim();
            String rhsText = rhs.getText().trim();
            if (lhsText.equalsIgnoreCase("null") && !currentObjectMap.get(rhs.getText()).equalsIgnoreCase("null")) {
                enterIF = true;
                enterELSE = false;

            } else if (rhsText.equalsIgnoreCase("null") && !currentObjectMap.get(lhs.getText()).equalsIgnoreCase("null")) {
                enterIF = true;
                enterELSE = false;

            } else if (!lhsText.equalsIgnoreCase("null") && !rhsText.equalsIgnoreCase("null")) { // if (x != 2)
                enterIF = true;
                enterELSE = true;
            }
            else { // x == null, but condition is x != null
                enterIF = false;
                enterELSE = true;
            }
            // Check the if condition for null pointers
            lhs.accept(this);
            rhs.accept(this);
        } else if (ctx.GE() != null || ctx.LE() != null || ctx.LT() != null || ctx.GT() != null || ctx.AND() != null || ctx.OR() != null) {
            enterIF = true;
            enterELSE = true;
            // Check the if condition for null pointers
            lhs.accept(this);
            rhs.accept(this);
        }
        else {
            if (lhs.primary() != null) {
                lhs.primary().accept(this);
            } else {
                lhs.expression(0).accept(this);
                lhs.expression(1).accept(this);
            }
            if (rhs.primary() != null) {
                rhs.primary().accept(this); // no more expressions on RHS
            } else {
                rhs.expression(0).accept(this);
                rhs.expression(1).accept(this);
            }
        }
        // null pointers:
        // int x = y, where y is null (uninitialzed)
        // someCall(x), where x is null
        // y = someCall(), no null assume fine
        //


//        String varName = ctx.expression(0).getText();
//        String value = "null";
//        if (!isAssignmentDeclared(objectMap, varName)) {
//            value = getValue(ctx.expression(0), ctx);// varName can be uninitialized --> getValue will print out error
//        }
//        // assign variable x = y, x = 1, x = null, x = y + 1
//        if (ctx.ASSIGN() != null) {
//            String assignmentValues = "not-null";
//            // if ctx.expression(1) has more than one expression, then it is an ADD, SUB, DIV, MUL
//            if (ctx.expression(1).expression().size() > 1) {
//                // check if y + 1, y + y, 1 + 1
//                // TODO: what about y + y + y + y + y ???????? --> nested expressions --> this doesn't work yet
//                if (ctx.expression(1).ADD() != null || ctx.expression(1).SUB() != null || ctx.expression(1).DIV() != null || ctx.expression(1).MUL() != null) {
//                    String currVal;
//                    // check values of left side of assignment
//                    for (JavaParser.ExpressionContext e : ctx.expression(1).expression()) {
//                        currVal = getValue(e, ctx); // handles errors too
//                        if (currVal.equalsIgnoreCase("null")) {
//                            assignmentValues = "null";
//                        }
//                        if (e.expression)
//                    }
//                    value = assignmentValues;
//                }
//            } else { // w = x; x unitialized
//                String currVal = getValue(ctx.expression(1), ctx);
//                if (currVal.equalsIgnoreCase("null")) {
//                    value = "null";
//                }
//            }
//            // if varName is not declared, do not add to map
//            // value = "null" if any assignmentValues are "null"
//            if (isAssignmentDeclared(objectMap, varName)) {
//                objectMap.put(varName, value);
//            }
//        } else if (ctx.EQUAL() != null) { // if (x == null) {...}
//            if (value == "null" || 1(value) == "null") {
//                if (objectMap.get(varName) == "null") {
//                    // go into this branch of if only
//                    JavaParser.StatementContext parentIf = (JavaParser.StatementContext) ctx.getParent().getParent();
//                    // First statement = if block
//                    parentIf.statement().get(0).accept(this);
//                    for (JavaParser.StatementContext stmt : parentIf.statement()) {
////                        visitStatement(stmt);
//                        stmt.accept(this);
//                    }
//                    // return and evaluate block;
//                    // TODO: get reference to statement.statement
//                }else {
//                    // skip this branch
//                }
//            } else { // x == 2 or x == y
//                // evaluate using pessimistic/optimistic approach
//            }
//        } else if (ctx.NOTEQUAL() != null) { // if (x != null)
//            String condition = getValue(ctx.expression(1), ctx);
//            if (condition == "null" || objectMap.get(value) == "null") {
//                if (objectMap.get(varName) != "null") {
//                    // go into this branch of if only
//
//                    int x = 1;
//                    // return and evaluate block;
//                    enterBranch = true;
//                    return null;
//                } else {
//                    // skip this branch
//                }
//
//            } else {
//                // evaluate using pessimistic/optimistic approach
//            }
//        }
//        enterBranch = false;
        return null;
    }



//    // value is not a variable --> either a primitive (1, "some string", true), or null
//    public String getValue(JavaParser.ExpressionContext expression, JavaParser.ExpressionContext ctx) {
//        String varName = expression.getText().trim();
//        String value;
//        if (expression.primary()!= null && expression.primary().identifier() != null) { // value is a variable y
//            if (isAssignmentDeclared(objectMap, varName)) { // declared variable
//                value = objectMap.get(varName);
//                if (value.equalsIgnoreCase("null")) {
//                    System.out.println("Variable " + varName + " at line " + ctx.start.getLine() + " may cause a null pointer exception."); //TODO: pass in ctx to add line num
//                }
//            } else { // undeclared variable
//                value = "null";
//                System.out.println("Variable " + varName + " at line " + ctx.start.getLine() + " is undeclared and will cause a null pointer exception."); //TODO: pass in ctx to add line num
//            }
//        } else { // value = 1, 2, "some string" etc.
//            value = "not-null";
//        }
//        return value;
//    }

    public Class visitPrimary(JavaParser.PrimaryContext ctx) {

        String value = "null";
        // check if literal or identifier
        if (ctx.identifier() != null) { // variable
            value = getValueFromPrimary(ctx);
        } else { // string or int or bool
            // value = "not-null";
            value = "not-null";
        }

        return null;
    }

    public String getValueFromPrimary(JavaParser.PrimaryContext ctx) {
        String varName = ctx.identifier().getText();
        String value;
        HashMap<String, String> currentObjectMap = getCurrentObjectMap();
        if (isAssignmentDeclared(currentObjectMap, varName)) { // declared variable
            value = currentObjectMap.get(varName);
            if (value.equalsIgnoreCase("null")) {
                System.out.println("Variable " + varName + " at line " + ctx.start.getLine() + " may cause a null pointer exception."); //TODO: pass in ctx to add line num
            }
        } else { // undeclared variable
            value = "null";
            System.out.println("Variable " + varName + " at line " + ctx.start.getLine() + " is undeclared and will cause a null pointer exception."); //TODO: pass in ctx to add line num
        }
        return value;
    }

    private HashMap<String, String> getCurrentObjectMap() {
        return objectMapList.get(idxStack.peek());
    }
}
