## How to run the program
First generate the ANTLR recognizer on the src/parser/JavaParser.g4 and src/parser/JavaLexer.g4 files. 
Then run the Main.java file which will prompt for a directory/file to analyze in the command line.
If the directory/file is in the Project2Group20 folder like in the example below you can just put the name of the file or directory (SomeProject).
```
Project2Group20/
├─ src/
...
└─ SomeProject/
```
If the directory/file is in another location you need to specify the full path to it (/home/someDir/SomeProject).
```
home/
└─ someDir/
    └─ SomeProject/
```
It will then output an output.html file that you can open with a web browser to see the results of the analysis.

## Supported Java Features
Core Java functionalities:

-   Class objects

-   Methods 

-   Basic statements:
    - Variable Declarations/Initializations

    -   References

    -   Function calls

    -   Arithmetic

    -   Etc.

-   Conditionals

-   For/While loops

-   Any combination of nested control flow + basic statements to any depth

## Assumptions
-   Proper coding practices

-   Program does not an any syntax/typing errors 

-   Each class has exactly 1 constructor (no overloading or lack of a constructor)
    - Constructors do not contain control flow or method calls

-   User is not trying to intentionally sabotage the program

-   Method parameters and returns are non-null

-   Method calls do not change the nullity of variables