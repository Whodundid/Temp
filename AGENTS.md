# coding conventions

These conventions apply to all Java source changes across Java projects that will ever be worked on.

## structure and whitespace

- Use the following major code categories in every file that is created except for small 1-4 line class files and records.
    1. static fields : for all static fields except for fields that relate to a static class instance.
    2. static instance : section for the static instance field, methods for getting/creating it.
    3. static classes/enums/records : classes, enums and records that make sense to keep within the scope of the same class.
    4. fields
    5. constructors
    6. abstracts
	7. default methods
    8. overrides
    9. methods
    10. internal methods
    11. internal helper methods
    12. getters
    13. setters
    14. static methods : methods that are static that are directly related to the concept of the class.
    15. static helper methods : static methods that aren't directly related to the class, but are used to help with concepts that the class does.
    
    The order that I listed each of those major categories in is exactly the order that these should be defined in for every file.
    
    Here is an example of what I mean by a 'static instance':
    ```
    public class Thing {
        
        //=================
        // Static Instance
        //=================
        
        private static Thing instance;
        public static Thing getInstance() {
            if (instance == null) {
                instance = new Thing();
            }
            return instance;
        }
        
        //==============
        // Constructors
        //==============
        
        /** Intentionally hidden constructor. */
        private Thing() {
            // hidden
        }
        
    }
    ```
	
	'Default Methods' is a wildcard here.
	Where every other major category is just the category name with borders, this one is defined as such:
	```
	{
		//=================
		// Default Methods
		//=================
		
		//-------------------------------------------------------------
		// These methods are intended to be overridden by implementing
		// classes and do nothing by default
		//-------------------------------------------------------------
		
		protected void doThing() throws Exception {}
		
		public void exportThing() {}
		
	}
	```
	Default methods are effectively interface default methods but implemented in a class.
	They serve a role similar to interface default methods: subclasses may override them, but they are not required to do so because the base implementation satisfies the contract.
    
    There are 2 kinds of categories: Major and Minor.
    All categories follow the EXACT SAME format with the only difference being that Major categories use '=' for their border
    and Minor use '-' for their border. Major Categories will also always have the first letter of every word be capitalized.
    Where as minor categories can optionally have lower-case words.
    
	Minor categories can also include clarifying statements or phrases:
	```
	public class Thing {
	
		//========
		// Fields
		//========
		
		private int x;
		private int y;
		
		//------------------------------------------
		// Special : Inspired from 'SomeOtherClass'
		//------------------------------------------
		
		private boolean isAmazing = true;
		
		//==============
		// Constructors
		//==============
		
		public Thing() { this(0, 0); }
		public Thing(int x, int y) {
			this.x = x;
			this.y = y;
		}
		
		//=========
		// Getters
		//=========
		
		public int getX() { return x; }
		public int getY() { return y; }
		public boolean isAmazing() { return isAmazing; }
		
	}
	```
	
    There can also be highly specific custom major categories if there are enough logically grouped methods that are all for one specific thing.
    
    Here is an example for a class with major and minor categories:
    ```
    public class ButtonThing {
    
        //===============
        // Static Fields
        //===============
        
        public static int count = 0;
        
        //========
        // Fields
        //========
        
        public int x;
        public int y;
        
        //--------------
        // button logic
        //--------------
        
        private int buttonPressCount;
        
        //==============
        // Constructors
        //==============
        
        public ButtonThing() {}
        public ButtonThing(int x, int y) {
            this.x = x;
            this.y = y;
        }
        
        //==============
        // Button Logic
        //==============
        
        public void createButton() { ... }
        public void renameButton(String val) { ... }
        public void resetButton() { ... }
        
        public synchronized void pressButton() {
            buttonPressCount++;
        }
        
        //=========
        // Getters
        //=========
        
        public int getX() { return x; }
        public int getY() { return y; }
        public int getButtonPressCount() { return buttonPressCount; }
        
        //=========
        // Setters
        //=========
        
        public void setX(int x) { this.x = x; }
        public void setY(int y) { this.y = y; }
        
    }
    ```
- When methods have many parameters which results in the signature going off the screen or just becoming visually too long, wrap the elements to a new line like so:
    ```
    void method(int firstParameter, int secondParameter, boolean thirdParameter, double fourthParameter, String fifthParameter, float sixthParameter) {
        ...
    }
    ```
    Should be converted to:
    ```
    void method(
        int firstParameter,
        int secondParameter,
        boolean thirdParameter,
        double fourthParameter,
        String fifthParameter,
        float sixthParameter
    ){
        ...
    }
    ```
    The spacing for the '){' is 100% intentional.
    This also applies to constructors, method calls, and if statements.
- Always put an empty line between the last element in a class and the line that contains the closing '}'.
- Non-empty files should always have an empty line at the end of their file.
- Use whitespace and empty lines to divide methods into clear logical sections.
- Do not write long uninterrupted stretches of statements. Group related setup,
  guards, state calculation, rendering, iteration, and cleanup separately.
- Prefer local variables for values used by later calls. Expand method-call
  arguments into named local variables before passing them onward, especially
  when the value is reused or represents an important piece of state.
- Keep methods readable by separating phases with blank lines, even when the
  language does not require it.
- Many (8 or more) static constants (final) of the same type can be declared with the following syntax:
	Example defining system property keys:
	```
	public class LaunchArguments {
		
		//======================================
		// Launch Argument System Property Keys
		//======================================
		
		public static final String
		
			//--------
			// Log4j2
			//--------
			
			LOG4J_CONFIGURATION_FILE               = "log4j.configurationFile",
			
			//-----------
			// Workspace
			//-----------
			
			WORKSPACE_START_ARGS                   = "workspace.start.args",
			WORKSPACE_CLIENT_BIND_ADDRESS          = "workspace.client.bind.address",
			WORKSPACE_SERVER_BIND_ADDRESS          = "workspace.server.bind.address",
			WORKSPACE_PERFORMANCE_LOGGING_INTERVAL = "workspace.performance.logging.interval",
			
			...
			
			//----------------------
			// Application Settings
			//----------------------
			
			START_APPLICATION_HEADLESS             = "start.application.headless"
		;
			
		...
		
	}
	```
	The '=' for each line being space aligned with other values is intentional to help with readability.
	The ';' coming back to the same indentation as the 'public static final String' is intentional to indicate the block is closed.
- Enums, regardless of how many values are defined, should define each value on its own line:
	Example:
	```
	public enum JavaDatatype {
    
		// Standard Java datatypes
		BOOLEAN,
		CHAR,
		BYTE,
		SHORT,
		INT,
		LONG,
		FLOAT,
		DOUBLE,
		STRING,
		
		// Abstract datatypes
		OBJECT,
		NUMBER,
		ARRAY,
		INTERFACE,
		LIST,
		MAP,
		SET,
		
		// Special types
		RECORD,
		MODULE,
		ANNOTATION,
		CONSTRUCTOR,
		METHOD,
		CLASS,
		ENUM,
		VOID,
		NULL,
		
		;
	}
	```
	The comma before the semicolon is optional, but the ';' on its own line with an empty line between the last enum value and the ';' is intentional.
- Fields, even of the same type, should always be defined on their own line.
- If a class implements many interfaces that results in the class signature going off the screen, wrap them below:
    Example:
    ```
    public class SomeClass<VeryLongParameterNameOne, VeryLongParameterNameTwo, VeryLongParameterNameThree> extends AnotherClass implements MyInterfaceOne, MyInterfaceTwo, MyInterfaceThree, MyInterfaceFour, MyInterfaceFive {
        
        //========
        // Fields
        //========
        
        private int x;
        private int y;
        
        ...
    }
    ```
    Should be converted to this:
    ```
    public class SomeClass
		<
			VeryLongParameterNameOne,
			VeryLongParameterNameTwo,
			VeryLongParameterNameThree
		>
		extends AnotherClass
        implements MyInterfaceOne,
                   MyInterfaceTwo,
                   MyInterfaceThree,
                   MyInterfaceFour,
                   MyInterfaceFive
    {
        //========
        // Fields
        //========
        
        private int x;
        private int y;
        
        ...
    }
    ```
	The removal of the empty line between the class signature line and the start of the 'Fields' major category is intentional.
	Now if the parameter names weren't horribly long:
	```
    public class SomeClass<A, B, C>
		extends AnotherClass
        implements MyInterfaceOne,
                   MyInterfaceTwo,
                   MyInterfaceThree,
                   MyInterfaceFour,
                   MyInterfaceFive
    {
        //========
        // Fields
        //========
        
        private int x;
        private int y;
        
        ...
    }
    ```
	If the interface names weren't super long or there just weren't that many:
	```
    public class SomeClass<A, B, C>
		extends AnotherClass
        implements InterfaceA, InterfaceB
    {
        //========
        // Fields
        //========
        
        private int x;
        private int y;
        
        ...
    }
    ```
	All of this to say, if the full class signature line doesn't end up becoming too long or going off the screen:
	```
    public class SomeClass<A, B, C> extends AnotherClass implements InterfaceA, InterfaceB {
	
        //========
        // Fields
        //========
        
        private int x;
        private int y;
        
        ...
    }
    ```
	Then this can be acceptable too.
	That being said, this example is about the maximum that I'd be comfortable with before wanting to wrap it to the next lines.

## comments

- Aside from proper nouns and required grammatical capitalization, comments within methods should be lowercase,
  including section comments and comments around branches or guard clauses.
- Use comments when they explain the purpose of an `if`/`else` branch, a guard,
  or a meaningful implementation section. Comments should describe intent,
  not restate the syntax.
- Comments in the middle of methods can also just be used to convey something that may not be entirely obvious within
  the confined scope of a method or even to reinforce the importance of something that *should* be obvious.
- Getters and Setters shouldn't have comments or Javadocs because their function is otherwise obvious.

## control flow

- Prefer guard statements and early returns over wrapping the main body in
  additional indentation.
- Ternary operator statements should always wrap their conditional inside of parentheses.
- There should at most be one ternary operator used on a single line.
- Ternary operator statements that are rather long can be wrapped as such:
	Example:
	```
	void method() {
		Object value = (someInteger > 0) ? new ExtremelyLongClassNameJustForTheSakeOfDemonstration(true, true, true) : new ExtremelyLongClassNameJustForTheSakeOfDemonstration(false, false, false);
		
		...
	}
	```
	Should be reformatted as such:
	```
	void method() {
		Object value = (someInteger > 0) 
			? new ExtremelyLongClassNameJustForTheSakeOfDemonstration(true, true, true)
			: new ExtremelyLongClassNameJustForTheSakeOfDemonstration(false, false, false)
		;
		
		...
	}
	```
	Note the ';' on its own line at the same indentation layer as the start of the statement. This is intentional to indicate the end of the statement.
- Use guard statements for invalid arguments, unavailable state, disabled behavior, and other conditions that let the method exit immediately.
- Guard statements should usually have some kind of comment directly above them stating what it's guarding against.
    Example:
    ```
    static void openFile(File f) {
        // if the file doesn't exist, then there's nothing to open
        if (EFileUtil.notExists(f)) return;
        
        ...
    }
    ```
- Keep the successful path at the normal indentation level whenever practical.
- Abbreviated local variable names are completely valid as long as their declaration line contains a comment at the end fully writing out their name
    Example:
    ```
    void method() {
        int w = getWidth();
        int iw = (w - borderWidth * 2); // inner width
    }
    ```
    Implied variables (see the very next bullet) will be exceptions to this rule.
- Local variable names can be one character long but only if they are for conveying otherwise obvious concepts:
    Examples:
    1. 'x' = x coordinate
    2. 'y' = y coordinate
    3. 'w' = width
    4. 'h' = height
    5. 'f' = file
    6. 'p' = path
    7. 'i' = (is an integer) => index
    8. 'j' = (is an integer) => nested secondary for-loop index
    9. 'k' = (is an integer) => nested tertiary for-loop index
    10. 'e' = exception (try/catch)
    11. 't' = throwable (try/catch)
- Local variable names can also just be first letter abbreviations for long class names:
    Example:
    1. 'var ictts = new IndividualConnectionTrackingTcpServer();'
    2. 'var lr = new LineReader();'
    3. 'var fos = new FileOutputStream(f);'
    4. 'var fis = new FileInputStream(f);'
    etc.
- 'val' is a perfectly fine method parameter name if the method only has one parameter and the method name contains or implies the parameter's concept.
- Extract boolean arguments for long control flow statements as named local variables:
    Example:
    ```
    void method() {
        if (x >= 0 && x < getWidth() && y >= 0 && y < getHeight() && isMouseInside) {
            ...
        }
        
        ...
    }
    ```
    Should be converted to:
    ```
    void method() {
        boolean mXIn = (x >= 0) && (x < getWidth()); // mouse x inside
        boolean mYIn = (y >= 0) && (y < getHeight()); // mouse y inside
        
        if (mXIn && mYIn && isMouseInside) {
            ...
        }
    }
    ```
    Where applicable, could also be converted to:
    ```
    void method() {
        boolean mXOut = (x < 0) || (x >= getWidth()); // mouse x outside
        boolean mYOut = (y < 0) || (y >= getHeight()); // mouse y outside
        
        // I like to leave some kind of comment stating why we are returning
        if (mXOut || mYOut || !isMouseInside) {
            return;
        }
        
        ...
    }
    ```

Here are some good examples of code to attempt coding to:
Example 1:
```
    private File findExistingWorldFile(File baseDir, File toFind) {
        // if there's nothing to find, then we're always going to return null
        if (toFind == null) return null;
        
        File existing = null;
        String toFindName = toFind.getName();
        
        // strip '.twld' to try to find world of matching name
        toFindName = toFindName.replace(".twld", "");
        
        // iterate across editor worlds dir to try and find a matching name
        for (File f : baseDir.listFiles()) {
            String fName = f.getName();
            fName = fName.replace(".twld", "");
            
            if (EUtil.isEqual(fName, toFindName)) {
                existing = f;
                break;
            }
        }
        
        return existing;
    }
```
Example 2:
```
package eutil.datatypes.boxes;

import static eutil.EUtil.*;

import eutil.EUtil;

/**
 * A grouping of two distinct object types.
 * 
 * @param <A>
 * @param <B>
 * 
 * @author Hunter Bragg
 * @since 1.0.0
 */
public class Box2<A, B> implements Comparable<Box2<A, B>> {
    
    //========
    // Fields
    //========
    
    private A a;
    private B b;
    
    //==============
    // Constructors
    //==============
    
    /** Creates a new Box2 comprised of null values. */
    public Box2() { this(null, null); }
    /** Creates a new Box2 comprised from given A and B values. */
    public Box2(A aIn, B bIn) { a = aIn; b = bIn; }
    /** Creates a new Box2 from a given Box2's values. */
    public Box2(Box2<A, B> boxIn) { a = boxIn.a; b = boxIn.b; }
    
    //===========
    // Overrides
    //===========
    
    @Override
    public String toString() {
        return "[" + a + ", " + b + "]";
    }
    
    @Override
    public int compareTo(Box2<A, B> o) {
        return (a instanceof Comparable c) ? c.compareTo(b) : 0;
    }
    
    //=========
    // Methods
    //=========
    
    /** Sets this box's A and B values to null. */
    public Box2<A, B> clear() { a = null; b = null; return this; }
    
    /** @return true if this box's A or B value matches the given obj. */
    public boolean contains(Object obj) {
        if (obj == null) return a == null || b == null;
        return anyMatch(obj, a, b);
    }
    
    /** @return true if this box's A value matches the given object. */
    public boolean containsA(Object obj) { return isEqual(a, obj); }
    /** @return true if this box's B value matches the given object. */
    public boolean containsB(Object obj) { return isEqual(b, obj); }
    
    /** @return true if this box's contents match the given box's contents. */
    public boolean compare(Box2<?, ?> boxIn) { return compare(boxIn.getA(), boxIn.getB()); }
    /** @return true if this box's contents match the given A and B values. */
    public boolean compare(Object inA, Object inB) { return isEqual(a, inA) && isEqual(b, inB); }
    
    /**
     * Returns true if any of this box's objects are null.
     * 
     * @return True if both A or B are null
     * @since 1.6.6
     */
    public boolean anyNull() {
        return EUtil.anyNull(a, b);
    }
    
    /**
     * Returns true if none of this box's objects are null.
     * 
     * @return True if both A and B are not null
     * @since 1.6.6
     */
    public boolean notNull() {
        return EUtil.notNull(a, b);
    }
    
    /**
     * Returns true if all of this box's objects are null.
     * 
     * @return True if both A and B are null
     * @since 1.6.6
     */
    public boolean allNull() {
        return EUtil.allNull(a, b);
    }
    
    //=========
    // Getters
    //=========
    
    /** @return the A value on this box. */
    public A getA() { return a; }
    /** @return the B value on this box. */
    public B getB() { return b; }
    
    //=========
    // Setters
    //=========
    
    /** Sets this box's values to the values of another box. */
    public Box2<A, B> set(Box2<A, B> boxIn) {
        a = (boxIn != null) ? boxIn.a : null;
        b = (boxIn != null) ? boxIn.b : null;
        return this;
    }
    
    /** Sets this box's values to the given A and B values. */
    public Box2<A, B> set(A obj, B val) { a = obj; b = val; return this; }
    /** Sets this box's A value to the given object. */
    public Box2<A, B> setA(A obj) { a = obj; return this; }
    /** Sets this box's B value to the given object. */
    public Box2<A, B> setB(B obj) { b = obj; return this; }
    
    //================
    // Static Methods
    //================
    
    /** Returns true if both boxes have the same contents. NOTE: returns false if either box (or both) is null.*/
    public static boolean compare(Box2<?, ?> box1, Box2<?, ?> box2) {
        return (box1 != null && box2 != null) ? box1.compare(box2) : false;
    }
    
}
```
