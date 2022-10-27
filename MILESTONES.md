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
