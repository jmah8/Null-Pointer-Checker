Milestone 5 contents Nov 25
- Status of final user study; any feedback and changes planned. 
  - Finishing implementation today/thursday → will get user testing after 
- Plans for final video (possible draft version). 
  - Go through static analysis checklist 
    - Infinitely many initial states/executions 
    - Branch conditions 
    - Loops/recursion 
    - Alias information / side effects 
    - Dynamically-determined program code 
    - concurrency
  - Go through user studies/comments
  - Features
  - limitations/restrictions of tool
- Planned timeline for the remaining days. 
  - Finish implementation  - ASAP
  - User study - ASAP after finish implementation
  - Video - Saturday-tuesday
  - Making visualization better
  
**TA Comment:**
- Document journey of the project - pivots/big changes, reasons why, design decisions (important), non trivial design choices
  - What differentiates our tool from other tools
  - Aliasing - This is a problem we found during implementation
    - we will only support primitives
    - TA: This should be ok because accessing fields is a code smell - justification to not support poor coding!!!!!!!!! Goes against encapsulation principle
    - Promising direction of future work !
  - Use Case - how help programmers
- Make presentation really good and stand out
- If it doesn’t work out, show how the tool can be expanded and be very useful even if it’s future work
- Sell the idea :)
- Reason the program’s dynamic execution

---

Milestone 4 Nov 18
- Status of implementation so far.
  - Strategy discussed
    - Maps of classes, concrete classes, variables, fields
  - Strategy:
      First Run:
      1. Visit every class in ANTLR hierarchy
      2. Visit all fields and constructors
         - Populate objectDefaultMap  map with default values (in constructor)
           - Map <String (class name), Map  <String, String> (field name -> field value)>
             - field value = “Null” || “Not Null” || “Class Name” 
           - We never update objectDefautMap again
      Second Run:
      3. Visit every class again 
         - Copy parameters into objectMap 
           - Assume parameters are not null 
             - If param is an object, copy value from objectDefaultMap 
         - Look up default field values for current class
         - Clone objectDefaultMap.get(“className”) map to objectMap
           - Map<String (varName), Map<String, String>>
             - Map<String, String> = objectDefaultMap.get(“className”)
           - Update the Map<String, String> to keep track of any newly initialized/modified  field value modification
         - objectMap gets nulled each time we finish evaluating a method
      4. As we analyze the methods (top down), append any errors to a string builder as they happen
      5. Returns method ASTs
      6. Return to method that was iterating the classes
         - Instantiate class AST using returned method ASTs (?)

- Plans for final user study.
  - Repeat user study with proper implementation and visualization and other CPSC students
- Planned timeline for the remaining days.
  - Finish MOST of implementation by milestone 4
- Progress against the timeline planned for your team, including the specific goals you defined (originally as part of Milestone 2) for Milestone 4; any revisions to Milestone 5 goals.
  - begin implementation with AST by next week (reading week) - Started → plan to finish most by milestone 4
  - research has been done on our idea and we have decided on which idea to use - DONE
  - need to do research on which framework to do --> DONE
  - Plan user study by Tuesday (Nov 9) - DONE
  - Meet on Wednesday Nov 10 to discuss user study and stuff - DONE
  - User study by Wed/Thurs (Nov 10-11) - DONE
    - Comments:
      - Include line number
      - Include File name
      - Better formatting → HTML code block with coloring (if have time)
      - Highlight lines that cause issues
      - Text file output
  - Complete implementation - milestone 5 - Started - plan to finish mostly by milestone 4 
  - Video by sunday after milestone 5
  - Visualization + Evaluator Nodes - Kris
  - Parser 
    - First Run - Branden
    - Second Run - pair program - Tentative Saturday Nov 19 1-2 ish
    
TA Comments:
  - Should analyze the control flow graph 
    - Different from AST 
    - Nodes are basic blocks and can have a lot of children, such as when we encounter an if/else or switch case, node can have a lot of children 
      - Knows what paths to take in the future Using AST is uncommon but maybe it is possible
  - How will we handle the case where value of variable depends on external input (user input)
    - Otherwise we only know the values that are constants ??????? 
  - Record dependencies


---

Milestone 3 - 11/14

- Mockup of how your project is planned to operate (as used for your first user study). Include any sketches/examples/scenarios.
  - Injecting analysis code into source code
  - We will be evaluating each method independently
    - Assume any parameters passed in  are NOT null
    - Keep a map of initialized variables?
     - TA: research how other tools do it, see how other people do it so we are aware of what already exists
      - Try to see what other tools do well/not well and improve on those
 - Notes about first user study results.
  - CPSC student - a few
  - How do we design it
    - Do we ask them to introduce null pointers or just write normal code and use the analyzer?
    - Should we ask what kind of null pointers they want us to identify
    - How many should we do
     - TA: present to the user the target and rational/use cases
      - What value this tool has to developers
      - Mockup of visualizations
      - Present example of code, and let user modify the code and use the tool
        - Have them observe if there’s things that were missed, or random errors that were caught
        - Get comments of what they would like changed/stay the same, and also the visualization, whether it is good/bad
 - Any changes to original design.
   - Evaluating each method independently (modular) while assuming parameters are not null
 - Progress against the timeline planned for your team, including the specific goals you defined (as part of Milestone 2) for Milestone 3; any revisions to future Milestone goals.
   - TA: have existing work researched ASAP (can try to run these tools to see how they work)
     - Very detailed understanding of approaches and libraries they use for the static analysis, basic methodologies ASAP
       - See if these libraries can help us with our project
     - Begin implementation by next week
   - Get ANTLR working and test it out - get done PRIOR to milestone 3
     - TA: if we need AST, can use ANTLR, but maybe we don’t need it
   - Likely same as milestone 2 planned  timeline → will discuss after user study

TA: in worst case we can modify existing code in case our analysis does not work

Tasks - do some prior to Nov 13 (or prior to TA check in):
 - Hand in milestone 3 - Paul
 - Finish up user study: https://docs.google.com/document/d/1LHNoKSJPCl_8EI3LUWDAIM5uIBaMYxJ763LIWe8CtdU/edit?usp=sharing
   - Aliasing - Paul + Branden
   - Looping - Paul + Branden
   - Ask 2 people (kris + paul)
 - ANTLR + Java grammar → try using the framework to parse to AST
   - Jonathan :)
 - Research existing null pointer exception tools
   - See what approaches and libraries they use
     - We can use those libraries too
     - https://findbugs.sourceforge.net/demo.html
     - https://marketplace.eclipse.org/content/findnpe
   - Visualization research
     - VS Code recommendations
       - https://code.visualstudio.com/docs/editor/intellisense
         - Instructions on how to customize when suggestions show up, but not WHAT suggestions
       - https://github.com/microsoft/vscode-extension-samples/tree/main/completions-sample/src
         - Example of extension that suggests autocomplete, but this isn’t really what we want
       - https://code.visualstudio.com/docs/editor/userdefinedsnippets
         - VS code snippets
         - Can utilize this to popup suggestions?
     - Kris


---

Milestone 2 - 11/4

Planned Idea:
- brief description
  - Java null pointer exception
    - Use Case: Finding basic errors that programmers may miss
    - What problem this will solve: Prevent programs from crashing in the case where null pointers are missed
- planned follow up tasks/features to design
  - Find framework that can convert Java to AST
  - Begin integration of framework to get AST (try using it)
  - Plan user study and execute if have time
  - decide if modular or not modularly checking
- planned division of responsibilies - we will work on everything together
  - Split up work for things we're checking 
    - if/then/else (no null checks (if x > 2), (if x == TRUE) --> pessimistic/optimistic)
      - if x has been initialized 
      - we don't know if x is null or not, so need to check both branches
    - if/then/else (null conditional (if x == null))
      - pay attention to the conditional bc we know if x is actually null or not so we can go to the correct branch
    - aliasing
    - while looping (bigger)
      - clearly defined termination
        - limit: we can only check a finite amount of loops
  - Research which framework to do
    - Antlr with premade Java grammars
  - Design visualization (sketch)
    - print statements
    - comment in code where error occurs (like highlighting the actual line and showing a comment beside it)
  - User Study Planning
    - Branden and Paul will discuss after TA meeting on Tuesday Nov 8

Progress so far and Roadmap:
- begin implementation with AST by next week (reading week)
- research has been done on our idea and we have decided on which idea to use
- need to do research on which framework to do --> DONE
- Plan user study by Tuesday (Nov 9)
- Meet on Wednesday Nov 10 to discuss user study and stuff 
- User study by Wed/Thurs (Nov 10-11)
- Complete implementation - milestone 5
- Video by sunday after milestone 5

Research for Ideas:
1. Visualization of how variables have changed throughout execution
- https://stackoverflow.com/questions/33370989/monitor-variables-of-a-running-program
- https://stackoverflow.com/questions/33172967/is-it-possible-to-watch-variables-at-runtime
- There doesn't seem to be a tool that monitors variables throughout execution, only debugger can do this
- We can do this by logging variable changes then creating a visualization, such as a graph 
- **TA Note:** address specific use case and what problems programmers would face while running, inspecting, debugging etc.

2. Python Static Type Checker
- Mypy does something similar 
  - https://mypy.readthedocs.io/en/stable/
  - Optional typing 
  - Will infer type on initialization even with no annotation and throw warning if type changed after 
  - For if conditionals seems to use first if type of variable 
  - Handles cases like if (False) or while (False) by not checking inside of it 
  - Has cases where some types are compatible with other similar types 
    - int is valid whenever float and complex are expected. 
    - float is valid whenever complex are expected. 
    - bytearray and memoryview are valid whenever bytes are expected.
- Can possibly choose to only accept programs that have type hints (declared types)
  - This is only supported for python 3.6 or higher 
  - Could be difficult to do if we choose to do it without declared types 
- Can simplify each case to 3 options:
  1. Types match
  2. Types do not match
  3. Not sure/not able to determine if types match
- **TA’s research:** instead of inferring precise type, check what type CAN the variable have 
  - Ex. var is param of function → what types can be passed to the function 
  - NUMBA 
  - Problems: if program is fully typed or has a lot of type hints, inferring the rest of the types doesn’t make a lot of sense bc existing work already does this 
    - Rarely encounter programs with such detailed typing 
      - So inferring types based on how it is used is better 
    - If a method is called on an object, can check to see if the object has that attribute that can be called by the method 
      - Figure out what is possible with the parameters vs what is being called
      
3. Java Static Null Pointer Exception
- More complicated cases (What we worked on with Alex)
  - Support cases of Aliasing 
    - X = null 
    - Y = null 
    - X = y 
    - Y = 2 
    - Then x should also be equal to 2 and not null
  - Non-immediate initialization
    - If an integer is declared, it’s implicitly assigned null 
    - If it’s initialized in a function call later on, how do we plan to handle these cases? 
      - Answer: we could follow the flow of the program and check to see that any dereferenced variable has been initialized first 
      - But this could get complicated. What if there’s many function calls and loops that make it hard to predict precisely if the variable ends up being initialized or not? 
        - Will be a design choice and have to consider trade-offs 
          - Allow more false-negatives or more false-positives 
          - Give up precision and just provide approximations 
            - “X might lead to a null pointer exception” vs “X will lead to a null pointer exception”
- Special cases like if then else with (x==null)
  - We can evaluate these with our prior knowledge of if x has been initialized or not 
  - So instead of pessimistic vs optimistic, we can choose the route that’s most likely to happen according to the state that we record (if x is null or not)
- Suggestions:
  - Try writing programs that are interesting that our analysis will find difficulty being precise, is wrong, or is useful
- Run from main or by itself?
  - Modular or everything together?
  - Running the code in the order it’s written will pose challenges like “what if function calls and loops get too complicated? Being exactly precise about whether or not a variable is initialized will become near impossible, which will lead to further unknowns down the line”
    - We can be less precise here 
    - In any situation, we know x is null, not null, or we don’t know what it is 
      - In the case we don’t know, we just provide less information (“X might lead to a null pointer exception”)
    - Running it modularly (every piece of code on it’s own)
      - Will lead to less precise approximations
        - Ex. evaluating a function on it’s own, we’ll never know if the argument passed in is null or not (unglike evaluating the code in the order it’s written, since we know what’s being passed in and how the function is being called)
          - So we can do things like 
            - This function will/will not create a null ptr exception if the argument is null/not bully
            - So if we assume that arguments are not null and evaluate according to that
              - May lead to false negatives
              - Arguments passed in might be null
            - If we assume arguments are always null
              - May lead to false positives
              - Then pretty much every method that dereferences its arguments will create a null ptr exception
- These are the design choices we’ll have to make 
- **TA:** alias analyzing is very complicated 
  - Narrow down the scope
  - How will we visualize the result
    - No significant visualization → print statements
    - Recommend to do visualization because most groups will probably be doing it
  - Problem -> TA can’t really help with this
  - Idea and complexity is reasonable


**TA Notes:**
- All our project ideas satisfy the requirements
- Write a detailed plan for milestone check in
- Visualization - Support good user navigation and draw prototypes so user can use project in intuitive way
  - For next checkin
- Write down:
  - What problems for programmers will this solve
  - What will the tool do exactly
  - Make a time schedule
  
---

Milestone 1 - 10/28

Ideas:

1. Visualisation of how variables have changed throughout the execution
Show original variable at compile time → Changes that occured during runtime

Example output:
```aidl
Thing {
    Name: thing
    Count: 1
}

Thing {
    Name: thing
    Count: 2
}
```
or 
```aidl
Var1:
0
5
12
2
```

Similar to visualizing a dataflow graph (want to record the changes during execution, need to add logic to the execution of the program)

Things to consider:
* How do variables interact with each other
* Doing this for certain languages can be more difficult i.e. Python
* Can add a function that can be called before an operation occurs to list down that the operation that was applied

2. Python Static Type checker
*  Requirements: Static and Python (no visualization)
*  Features:
    *  Checking if declared type and actual type same
    *   If passing in parameters of intended types
    *   Returning variables of intended types
*   Conditionals/Loops:
    *  Pessimistic vs optimistic
*   Research existing tools for python typing, and try to implement a feature that existing tools to not already support
*   NUMBA - can look into this
    * https://numba.pydata.org/


3. Static Null Pointer exception for Java
*    Requirements: Static Check and Java (no graphing)
*   Features:
    *   Checking null dereference (object and object fields)
        *   Probably do something like the static initialization checks we did in proj 1
    *   Conditionals (Optimistic vs pessimistic, etc)
    *   Loops (to a degree)
        *   Loops that have clearly defined terminations? 
        *   Other things to consider:
            *   Loops containing function calls
            *   Loops containing loops
*   Alias analysis - look into this
