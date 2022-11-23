package parser;

import ast.Class;
import ast.CompilationUnit;
import ast.Node;
import enums.ExpressionType;
import org.antlr.v4.runtime.tree.TerminalNode;

import java.util.*;

// first run --> classes and fields
// second run --> constructor and changes
    // classDefaultValueMap map<classname, map<set of strings><strings>>
        // each time modify, need to clone, modify, replace original
// third run --> need to know fields that a class has
public class ParseToAST extends JavaParserBaseVisitor<Node> {

    // details the values that class fields have at the moment of instantiation
    // Hashmap<ClassName, HashMap<Set<FieldName>, (FieldValue)>>
    // Field value is either "null", "non-null" or a className
    private HashMap<String, HashMap<Set<String>, Object>> classDefaultValueMap = new HashMap<>();

    //object map: maps a set of varName (for aliasing) to a map of field/values (similar to concrete map but this maps the CURRENT values vs. default values) (use a fresh one PER method)
    // it's an object because an object's fields can be either a primitive or an object (which means it has to be a HashMap as we need to keep track of its values as well)
    private HashMap<Set<String>, Object> objectMap = new HashMap<>(); //where object = HashMap<String, String> or String


    //TODO: program complains when I try to return CompilationUnit instead of Node and idk why cause that's how we/TinyVars did it before
    public CompilationUnit visitCompilationUnit(JavaParser.CompilationUnitContext ctx) {

        List<Class> classes = new ArrayList<>();
        CompilationUnit compilationUnit = new CompilationUnit(classes);

        List<JavaParser.TypeDeclarationContext> typeDeclarations = getTypeDeclarations(ctx);

        List<JavaParser.ClassDeclarationContext> classDeclarations = getClassDeclarations(typeDeclarations);


        firstAndSecondRun(ctx);

        int x = 2;
        thirdRun(classDeclarations);
        return compilationUnit;

    }


    private void firstAndSecondRun(JavaParser.CompilationUnitContext ctx) {

        List<JavaParser.TypeDeclarationContext> typeDeclarations = getTypeDeclarations(ctx);

        List<JavaParser.ClassDeclarationContext> classDeclarations = getClassDeclarations(typeDeclarations);

        firstRun(classDeclarations);

        secondRun(classDeclarations);

        int x = 2;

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

            HashMap<Set<String>, Object> fieldNameToFieldValue;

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
            //            convertClassNamesToHashMap(className);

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

    private void convertClassNamesToHashMap(String className) {
        HashMap<Set<String>, Object> fieldNameToFieldValue = classDefaultValueMap.get(className);

//        Map<String, Object> originalMap = new HashMap<>();
//        String json = new Gson().toJson(originalMap);
//        Map<String, Object> mapCopy = new Gson().fromJson(
//                json, new TypeToken<Map<String, Object>>() {}.getType());

        for (Map.Entry<Set<String>, Object> entry : fieldNameToFieldValue.entrySet()) {

            Object value = entry.getValue();

            if (value != "null" && value != "non-null") {

                // this means that the class has not been defined by the user (Ex. ArrayList, HashMap, etc)
                // we will treat this as a regular not-null primitive
                String newValue = "non-null";

                if (classDefaultValueMap.containsKey(value)) {
                    // replace the className (a String placeholder) with the HashMap for the existing entry
                    // clone is necessary to stop conversion at the second level (object as fields)
                    newValue = (String) classDefaultValueMap.get(value).clone();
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
            classDefaultValueMap.get(className).put(Set.of(fieldName), "null");
        }
    }

    // Updates classDefaultValueMap for variables instantiated to classNames
    private void handleInitializeCreator(JavaParser.CreatorContext creatorContext, String fieldName, String className) {
        String instantiatedClassName = creatorContext.createdName().identifier().get(0).getText();

        HashMap<Set<String>, Object> fieldNameToFieldValue = classDefaultValueMap.get(className);
        fieldNameToFieldValue.put(Set.of(fieldName), instantiatedClassName);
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

        HashMap<Set<String>, Object> fieldNameToFieldValue = classDefaultValueMap.get(className);

        // if the NULL_LITERAL() is null, it means the assigned value was NOT null
        if (literal.NULL_LITERAL() == null) {
            fieldNameToFieldValue.put(Set.of(fieldName), "non-null");
        } else {
            fieldNameToFieldValue.put(Set.of(fieldName), "null");
        }
    }

    // Updates classDefaultValueMap for variables instantiated to other variables (either primitive or aliasing)
    private void handlePrimaryIdentifier(JavaParser.IdentifierContext identifier, String fieldName, String className) {
        // Ex. a = b
        // here, we check that we've seen b before
        // if we haven't seen b before both in the fields or the parameters, we'll just set a to null as the default state for now
        // TODO: might need to revisit this

//        HashMap<Set<String>, String> fieldNameToFieldValue = classDefaultValueMap.get(className);

        String identifierName = identifier.getText();

        handleAssignment(className, fieldName, identifierName, new HashMap<>());

//        Set<Set<String>> keySets = fieldNameToFieldValue.keySet();
//        Set<String> keySet = new HashSet<>();
//
//        for(Set<String> ks : keySets) {
//
//            if (ks.contains(identifierName)) {
//                keySet = ks;
//                break;
//            }
//        }
//
//        // At this point during the first run, all object values are strings - we haven't converted className strings into
//        // <field,value> HashMaps yet
//
//        if (fieldNameToFieldValue.containsKey(keySet)) {
//            String ksValue = fieldNameToFieldValue.get(keySet);
//
//            // it is a primitive, so create a new entry with the new variable with the value of what it was assigned
//            if (ksValue == "null" || ksValue == "non-null") {
//                // look up value for what it points to
//                fieldNameToFieldValue.put(Set.of(fieldName), ksValue);
//            } else {
//                // it is object, means the value was a className -> so we add our variable to the set
//                keySet.add(fieldName);
//            }
//
//        } else {
//            //TODO: in this case, we're setting a variable equal to a variable we haven't seen before, so we should log a NPE
//        }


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

        HashMap<String, String> parameterNamesToType = getParameters(ctx.formalParameters());

        //Any variable that is NOT declared by the fields already inside the constructor will be ignored as they aren't part of an
        // objects default state. Those variables will be checked for in our second run as well.

        // Additionally, anything that's declared inside a method will be listed as a "localVariableDeclaration" under blockStatement
        // Whereas assignments to fields will show up as a "statement"

        JavaParser.BlockContext block = ctx.block();
        List<JavaParser.BlockStatementContext> blockStatements = block.blockStatement();

        for (JavaParser.BlockStatementContext blockStatement : blockStatements) {

            JavaParser.StatementContext statement = blockStatement.statement();

            // As mentioned before, things like declaration + assignment (local var decl) will not be found as a statement
            if (statement != null) {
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
                            String assignment = (String) getAssignmentNameFromExpression(childExpressions.get(1), parameterNamesToType, className);

                            handleAssignment(className, variableName, assignment, parameterNamesToType);

                        }
                    }

                }
            }

        }

    }

    // Returns a Map of the varNames of parameters passed into a constructor mapped to their value
    // if it's an object, value will be the className
    // if it's a primitive, value will be "non-null"
    public HashMap<String, String> getParameters(JavaParser.FormalParametersContext ctx) {

        JavaParser.FormalParameterListContext parameters = ctx.formalParameterList();

        HashMap<String, String> parameterNamesToType = new HashMap<>();

        if (parameters != null) {
            List<JavaParser.FormalParameterContext> parametersList = parameters.formalParameter();

            for (JavaParser.FormalParameterContext parameter : parametersList) {

                // get the type of the parameter
                JavaParser.TypeTypeContext typeContext = parameter.typeType();

                JavaParser.ClassOrInterfaceTypeContext classOrInterfaceTypeContext = typeContext.classOrInterfaceType();
                JavaParser.PrimitiveTypeContext primitiveTypeContext = typeContext.primitiveType();

                String typeName;

                // if it's of type object, get the className
                if (classOrInterfaceTypeContext != null) {
                    typeName = classOrInterfaceTypeContext.identifier().get(0).getText();
                } else if (primitiveTypeContext != null) {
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
    public String getVariableNameFromExpression(JavaParser.ExpressionContext expression) {

        JavaParser.PrimaryContext primary = expression.primary();

        return primary.identifier().getText();
    }

    // Parameters:
    // expression: is the second half of the assignment expression
    // constructorParameters: HashMap of parameters passed in
    // className: name of the class for which we're modifying the fields
    // Returns the assignment name based on an expression (either "null" "non-null" or a className or identifierName)
    public Object getAssignmentNameFromExpression(JavaParser.ExpressionContext expression, HashMap<String, String> parameters, String className) {

        if (expression != null) {

            // variables or primitives
            JavaParser.PrimaryContext primary = expression.primary();

            // new objects
            JavaParser.CreatorContext creator = expression.creator();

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
                    // TODO: might need to revisit this

                    HashMap<Set<String>, Object> fieldNameToFieldValue = classDefaultValueMap.get(className);

                    String identifierName = identifier.getText();


                    // we importantly check parameters first in case a parameter name matches a current field name
                    // if we checked the other way around, we'd be setting the field's value to what it currently is
                    if (parameters.containsKey(identifierName)) {

                        // if it's in the parameter list, we use whatever type/value the parameter is
                        // if it's an object, the parameter map will hold it's className
                        // if it's a primitive, the parameter map will hold "non-null";
                        return parameters.get(identifierName);

                    } else if (isAssignmentInFields(fieldNameToFieldValue, identifierName)) {

                        // check if we've seen it before, then return the value it has if we have
                        Set<Set<String>> keySets = fieldNameToFieldValue.keySet();


                        for (Set<String> ks : keySets) {

                            if (ks.contains(identifierName)) {

                                Object fieldValue = fieldNameToFieldValue.get(ks);

                                // if it's a primitive, return the value of it
                                if (fieldValue == "null" || fieldValue == "non-null") {

                                    return fieldValue;

                                } else {

                                    // if it's an object, we have to return the identifier name so we can add our variable to the same set
                                    return identifierName;

                                }
                            }
                        }

                    } else {

                        // if it's neither been seen before nor passed in, then we return null
                        return "null";
                    }

                }


            } else if (creator != null) {

                String instantiatedClassName = creator.createdName().identifier().get(0).getText();
                return instantiatedClassName;
            }

        }
        return null;
    }

    // Checks if assignment identifier is a field we've seen before
    public boolean isAssignmentInFields(HashMap<Set<String>, Object> fieldNamesToFieldValues, String assignmentName) {

        for (Set<String> fieldNames : fieldNamesToFieldValues.keySet()) {
            if (fieldNames.contains(assignmentName)) {
                return true;
            }
        }

        return false;
    }

    // Handles the modification of a class's fieldValue Map depending on assignments
    public void handleAssignment(String className, String fieldName, String assignmentValue, HashMap<String, String> parameterNamesToTypes) {

        HashMap<Set<String>, Object> fieldNameToFieldValues = classDefaultValueMap.get(className);

        // there's a set containing the variable on the left side
        if (isAssignmentInFields(fieldNameToFieldValues, fieldName)) {

            Set<String> foundSet = getInnerHashMapSetForVariable(fieldNameToFieldValues, fieldName);
            String fieldValue = (String) getInnerHashMapValueForVariable(fieldNameToFieldValues, fieldName);
            String assignmentValuesValue = (String) getInnerHashMapValueForVariable(fieldNameToFieldValues, assignmentValue);

            if (fieldValue == "null" || fieldValue == "non-null") {

                reassignToPrimitiveBasedOnAliasing(fieldNameToFieldValues, foundSet, className, fieldName, assignmentValue);

            } else {

                // if we're assigning it to an existing field that's pointing to an object
                // Primary d = new Primary();
                // e = d;
                if (!classDefaultValueMap.containsKey(assignmentValue)) {
                    // figure out if assigned variable is primitive or not
                    // if so, look up value for assigned variable and assign that to the current variable
                    // if not (assigned variable is an object), add current variable to the set that contains the assigned variable

                    // checking if the assignment is to a field
                    if (isAssignmentInFields(fieldNameToFieldValues, assignmentValue)) {

                        if (assignmentValuesValue == "null" || assignmentValuesValue == "non-null") { // assigned variable is primitive

                            reassignToPrimitiveBasedOnAliasing(fieldNameToFieldValues, foundSet, className, fieldName, assignmentValue);

                        } else {
                            // assigned variable is an object

                            if (foundSet.size() == 1) {

                                // a single aliasing object or primitive is being assigned to an aliasing object
                                // remove the existing entry for e and add it to the set that it now points to
                                updateHashSetAddAliasPreviouslyPrimitive(fieldNameToFieldValues, fieldName, assignmentValue);

                            } else {

                                // an aliasing object is assigned to another aliasing object
                                // remove e from the set that it was in before and add it to the set that it now points to
                                updateHashSetUpdateAlias(fieldNameToFieldValues, fieldName, assignmentValue);

                            }
                        }
                    } else {

                        // when assigning a previously aliasing object variable to null
                        reassignToPrimitiveBasedOnAliasing(fieldNameToFieldValues, foundSet, className, fieldName, assignmentValue);

                    }

                } else {
                    // this is the case where an existing variable is assigned a new class
                    reassignToPrimitiveBasedOnAliasing(fieldNameToFieldValues, foundSet, className, fieldName, assignmentValue);
                }
            }
        } else { // assigning to a new variable/field that did not have a previously assigned value

            // assigning a new field to a primitive
            if (assignmentValue == "null" || assignmentValue == "non-null") {

                classDefaultValueMap.get(className).put(Set.of(fieldName), assignmentValue);

            } else {
                // Assigning to a new class object or an existing field

                // assigning a new field to an existing field
                if (isAssignmentInFields(fieldNameToFieldValues, assignmentValue)) {

                    // check if assignmentValuesValue is primitive or className
                    String assignmentValuesValue = (String) getInnerHashMapValueForVariable(fieldNameToFieldValues, assignmentValue);

                    if (assignmentValuesValue == "null" || assignmentValuesValue == "non-null") {

                        classDefaultValueMap.get(className).put(Set.of(fieldName), assignmentValuesValue);

                    } else {

                        updateHashSetAddAliasNotYetAssigned(fieldNameToFieldValues, fieldName, assignmentValue);

                    }

                } else {

                    // case where we're initializing a new field as a new class object
                    classDefaultValueMap.get(className).put(Set.of(fieldName), assignmentValue);

                }

            }

        }
    }

    private void reassignToPrimitiveBasedOnAliasing(HashMap<Set<String>, Object> fieldNameToFieldValues, Set<String> foundSet, String className, String fieldName, String assignmentValue) {
        if (foundSet.size() == 1) {

            classDefaultValueMap.get(className).put(foundSet, assignmentValue);

        } else {

            // if the variable is aliasing
            // remove e from the set that it was in before and add it to its own set with assignedValue as value
            updateHashSetRemoveAlias(fieldNameToFieldValues, fieldName, assignmentValue);

        }
    }

    // Case for when an aliasing variable is assigned to null
    // remove fieldName from the set it is currently in and then:
    //   - add back the removed entry but with the fieldName no longer in the set
    //   - add a new entry for the fieldName that was just removed where it has its own set
    private void updateHashSetRemoveAlias(HashMap<Set<String>, Object> fieldNameToFieldValues, String variableName, String newValue) {

        // the current set (the key) and its value
        Set<String> foundSet = getInnerHashMapSetForVariable(fieldNameToFieldValues, variableName);
        String foundSetValue = (String) getInnerHashMapValueForVariable(fieldNameToFieldValues, variableName);

        // make a copy of the original set as a mutable set and remove the variable
        Set<String> updatedSet = new HashSet<>(foundSet);
        updatedSet.remove(variableName);

        // remove the original entry from the hashmap
        fieldNameToFieldValues.remove(foundSet);

        // add the following:
        fieldNameToFieldValues.put(Collections.unmodifiableSet(updatedSet), foundSetValue);      // the updated original set with the variable removed
        fieldNameToFieldValues.put(Set.of(variableName), newValue); // a new entry for the removed variable with its new value

    }

    // Case when a primitive (or a single aliasing variable) is assigned an aliasing object
    // remove the set that we want to add the new fieldName and also the set its currently assigned to and add back a new set with fieldName added to the set:
    private void updateHashSetAddAliasPreviouslyPrimitive(HashMap<Set<String>, Object> fieldNameToFieldValues, String variableName, String assignmentValue) {

        // the set (the key) for the variable that is getting a value assigned to it
        Set<String> variableFoundSet = getInnerHashMapSetForVariable(fieldNameToFieldValues, variableName);

        // the set (the key) and its value for the variable that is being assigned
        Set<String> assignmentFoundSet = getInnerHashMapSetForVariable(fieldNameToFieldValues, assignmentValue);
        String assignmentFoundSetValue = (String) getInnerHashMapValueForVariable(fieldNameToFieldValues, assignmentValue);

        // make a copy of the set (that the variable is being assigned to) as a mutable set and add the variable
        Set<String> updatedSet = new HashSet<>(assignmentFoundSet);
        updatedSet.add(variableName);

        // remove the original entries from the hashmap
        fieldNameToFieldValues.remove(variableFoundSet);
        fieldNameToFieldValues.remove(assignmentFoundSet);

        // add the updated original set with the variable removed
        fieldNameToFieldValues.put(Collections.unmodifiableSet(updatedSet), assignmentFoundSetValue);

    }

    // Case when a new unassigned variable is assigned an aliasing object
    // remove the set that we want to add the new fieldName to and add back a new set with fieldName added to the set:
    private void updateHashSetAddAliasNotYetAssigned(HashMap<Set<String>, Object> fieldNameToFieldValues, String variableName, String assignmentValue) {

        // the set (the key) and its value for the variable that is being assigned
        Set<String> assignmentFoundSet = getInnerHashMapSetForVariable(fieldNameToFieldValues, assignmentValue);
        String assignmentFoundSetValue = (String) getInnerHashMapValueForVariable(fieldNameToFieldValues, assignmentValue);

        // make a copy of the set (that the variable is being assigned to) as a mutable set and add the variable
        Set<String> updatedSet = new HashSet<>(assignmentFoundSet);
        updatedSet.add(variableName);

        // remove the original entries from the hashmap
        fieldNameToFieldValues.remove(assignmentFoundSet);

        // add the updated original set with the variable removed
        fieldNameToFieldValues.put(Collections.unmodifiableSet(updatedSet), assignmentFoundSetValue);

    }

    // Case where variable was previously aliased to one set, but is reassigned to alias to another set
    // 1. Remove the set the variable was previously in (alias) and add it back without the variable in it,
    // 2. Then make mutable copy of the new set we want to add the variable to and remove that original set
    // 3. Add an updated set with the variable in it along with other variables it aliases to
    private void updateHashSetUpdateAlias(HashMap<Set<String>, Object> fieldNameToFieldValues, String variableName, String assignmentValue) {

        // the set (the key) for the variable that is getting a value assigned to it
        Set<String> variableFoundSet = getInnerHashMapSetForVariable(fieldNameToFieldValues, variableName);
        String variableFoundSetValue = (String) getInnerHashMapValueForVariable(fieldNameToFieldValues, variableName);

        // the set (the key) and its value for the variable that is being assigned
        Set<String> assignmentFoundSet = getInnerHashMapSetForVariable(fieldNameToFieldValues, assignmentValue);
        String assignmentFoundSetValue = (String) getInnerHashMapValueForVariable(fieldNameToFieldValues, assignmentValue);

        // make a copy of the original set as a mutable set and remove the variable
        Set<String> originalSet = new HashSet<>(variableFoundSet);
        originalSet.remove(variableName);

        // make a copy of the new set as a mutable set and add the variable
        Set<String> newSet = new HashSet<>(assignmentFoundSet);
        newSet.add(variableName);

        // remove the two original entries from the hashmap
        fieldNameToFieldValues.remove(variableFoundSet);
        fieldNameToFieldValues.remove(assignmentFoundSet);

        // add the following:
        fieldNameToFieldValues.put(Collections.unmodifiableSet(originalSet), variableFoundSetValue);    // the updated original set with the variable removed
        fieldNameToFieldValues.put(Collections.unmodifiableSet(newSet), assignmentFoundSetValue);       // the updated original set with the variable removed

    }

    private Object getInnerHashMapValueForVariable(HashMap<Set<String>, Object> fieldNamesToFieldValues, String variableName) {


        for (Set<String> fieldNames : fieldNamesToFieldValues.keySet()) {

            if (fieldNames.contains(variableName)) {
                return fieldNamesToFieldValues.get(fieldNames);
            }
        }

        return null;
    }

    private Set<String> getInnerHashMapSetForVariable(HashMap<Set<String>, Object> fieldNamesToFieldValues, String variableName) {

        for (Set<String> fieldNames : fieldNamesToFieldValues.keySet()) {

            if (fieldNames.contains(variableName)) {
                return fieldNames;
            }
        }
        return null;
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
            Object keyValue = parameters.get(key); // TODO: check if need to change getParameters to <String, Object>
            if (keyValue.toString() != "non-null") {
                objectMap.put(Set.of(key), classDefaultValueMap.get(keyValue.toString()));
            }
            else {
                objectMap.put(Set.of(key),keyValue); //TODO: paul this is correct right lol
            }
        }

        for (JavaParser.BlockStatementContext cd: ctx.methodBody().block().blockStatement()) {
            if (cd.localVariableDeclaration() != null) {
                cd.localVariableDeclaration().accept(this);
            }
        }
        // loop over blockStatements
            // check if localVariableDeclaration or Statement
        /*
                // if localVariableDeclaration
                    // check if variableInitializer != null
                        // != null --> primitive: objectMap.put(Set.of(varName), "not-null"
                        //         --> classObject: get identifier (className) --> objectMap.put(Set.of(varName), default class values)
                        // null --> primitive or classObject: objectMap.put(Set.of(varName), "null")

         */
                // if Statement --> VISIT STATEMENT --> includes x = 3, if (...), for(...)
                    // if IF
                        // check condition --> parExpression. ---> identifier to get varName
                                            // --> == || !=
                                            //  NULL_LITERAL --> check objectMap if NULL / !NULL
                                            // OR NULL_LITERAL == x
                            // if condition satisfied, enter branch
                            // not satisfied, skip!
                    // if FOR
                    // ignore WHILE :)

        // go through method body
        // go through blockStatements
            // update objectMap
        // visit localVariable
        // visit statement
        // check if/for using visits --> if branches can't modify objectMap because each branch has different statements so make a copy within that visit(?) method

        // any method calls, assume no error
        // PrimaryClass x = someMethod() --> assume x has the default values --> put in objectMap
        // any variable currently null = someMethod() --> assume not null now

        return null;
    }

    public Class visitLocalVariableDeclaration(JavaParser.LocalVariableDeclarationContext ctx) {
       int i = ctx.variableDeclarators().variableDeclarator().size() - 1;
       if (ctx.variableDeclarators().variableDeclarator(i).variableInitializer() != null) {
           // check if "NULL_LITERAL", else "not null" or className --> get default values
           // add this value to all declarators
           // check type
           Object value;
           if (ctx.typeType().primitiveType() != null) { // primitive
               value = "not-null";
           } else { //  class
               value = classDefaultValueMap.get(ctx.typeType().classOrInterfaceType().identifier(0).getText());
           }
           for (JavaParser.VariableDeclaratorContext cd: ctx.variableDeclarators().variableDeclarator()) {
               objectMap.put(Set.of(cd.variableDeclaratorId().identifier().getText()), value);
           }
       } else { // no variableInitializer
           for (JavaParser.VariableDeclaratorContext cd: ctx.variableDeclarators().variableDeclarator()) {
               objectMap.put(Set.of(cd.variableDeclaratorId().identifier().getText()), "null");
           }
       }

        return null;
    }

}
