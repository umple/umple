/*

 Copyright: All contributers to the Umple Project

 This file is made available subject to the open source license found at:
 https://umple.org/license

*/

package cruise.umple.compiler;

import java.io.File;
import cruise.umple.compiler.Requirement;
import cruise.umple.compiler.ReqImplementation;
import java.util.*;

import org.junit.*;

import cruise.umple.parser.ErrorMessage;
import cruise.umple.parser.ErrorTypeSingleton;
import cruise.umple.parser.ParseResult;
import cruise.umple.parser.Position;
import cruise.umple.parser.analysis.RuleBasedParser;
import cruise.umple.util.*;

import java.io.*;

import cruise.umple.parser.Token;
import cruise.umple.parser.TokenTest;
import cruise.umple.parser.Position;
import cruise.umple.util.SampleFileWriter;
import cruise.umple.compiler.exceptions.*;

public class UmpleParserTest
{

  public UmpleParser parser;
  public UmpleModel model;
  public String pathToInput;
  public String umpleParserName;

  @Before
  public void setUp()
  {
    pathToInput = SampleFileWriter.rationalize("test/cruise/umple/compiler");
    umpleParserName = "cruise.umple.compiler.UmpleInternalParser";
  }


  @Test
  public void compositionParseTest() {
	  assertSimpleParse("011_compositionParseTest_indDef.ump");
	  assertSimpleParse("011_compositionParseTest_inlineDef.ump");
  }

  @Test
  public void compositionParseTest_leftVarNames() {
	  assertSimpleParse("011_compositionParseTest_leftVarNames.ump");
  }

  @Test
  public void compositionParseTest_DoubleDefinition() {
	  assertFailedParse("011_compositionParseTest_doubleDirected.ump", 1502);
  }

  // Issue #2167: Brace mismatch error position tests
  // These tests check that analyzeToplevelException emits the right error code.
  // The parse itself "succeeds" (toplevelException catch-all absorbs malformed input)
  // but error messages are recorded during analysis.
  private void assertBraceMismatchError(String filename, int expectedError) {
    parse(filename);
    boolean found = false;
    for (int i = 0; i < parser.getParseResult().numberOfErrorMessages(); i++) {
      if (parser.getParseResult().getErrorMessage(i).getErrorType().getErrorCode() == expectedError) {
        found = true;
        break;
      }
    }
    Assert.assertTrue("Expected error " + expectedError + " in " + filename
      + " but found errors: " + errorCodesToString(), found);
  }

  private void assertBraceMismatchErrorAtLine(String filename, int expectedError, int expectedLine) {
    parse(filename);
    boolean found = false;
    for (int i = 0; i < parser.getParseResult().numberOfErrorMessages(); i++) {
      ErrorMessage em = parser.getParseResult().getErrorMessage(i);
      if (em.getErrorType().getErrorCode() == expectedError) {
        Assert.assertEquals("Error " + expectedError + " in " + filename
          + " expected at line " + expectedLine + " but was at line "
          + em.getPosition().getLineNumber(),
          expectedLine, em.getPosition().getLineNumber());
        found = true;
        break;
      }
    }
    Assert.assertTrue("Expected error " + expectedError + " in " + filename
      + " but found errors: " + errorCodesToString(), found);
  }

  private String errorCodesToString() {
    StringBuilder sb = new StringBuilder("[");
    for (int i = 0; i < parser.getParseResult().numberOfErrorMessages(); i++) {
      if (i > 0) sb.append(", ");
      ErrorMessage em = parser.getParseResult().getErrorMessage(i);
      sb.append(em.getErrorType().getErrorCode());
      sb.append("@L").append(em.getPosition().getLineNumber());
    }
    sb.append("]");
    return sb.toString();
  }

  @Test
  public void braceMismatch_extraOpenBrace() {
    // Extra { on line 10 of the fixture
    assertBraceMismatchErrorAtLine("2167_extraOpenBrace.ump", 1504, 10);
  }

  @Test
  public void braceMismatch_missingCloseBrace() {
    // Missing } at EOF — falls back to 1502 at construct start (line 1)
    assertBraceMismatchErrorAtLine("2167_missingCloseBrace.ump", 1502, 1);
  }

  @Test
  public void braceMismatch_extraCloseBrace() {
    // Extra } at top level is caught by checkForUnintendedBracket (1016)
    assertBraceMismatchError("2167_extraCloseBrace.ump", 1016);
  }

  @Test
  public void braceMismatch_twoMalformedClasses() {
    // Extra { on line 2 of class X
    assertBraceMismatchErrorAtLine("2167_twoMalformedClasses.ump", 1504, 2);
  }

  @Test
  public void braceMismatch_bracesInComments() {
    // Extra { on line 4 (braces in comments on lines 2-3 are ignored)
    assertBraceMismatchErrorAtLine("2167_bracesInComments.ump", 1504, 4);
  }

  @Test
  public void braceMismatch_bracesInStrings() {
    // Extra { on line 2
    assertBraceMismatchErrorAtLine("2167_bracesInStrings.ump", 1504, 2);
  }

  @Test
  public void braceMismatch_malformedThenValid() {
    // Falls back to 1502 at construct start (line 1)
    assertBraceMismatchErrorAtLine("2167_malformedThenValid.ump", 1502, 1);
  }

  @Test
  public void braceMismatch_malformedWithInnerClass() {
    // Extra { on line 3
    assertBraceMismatchErrorAtLine("2167_malformedWithInnerClass.ump", 1504, 3);
  }

  @Test
  public void braceMismatch_bodyMemberThenExtraBrace() {
    // Body member "t;" followed by extra { on line 3
    // Semicolon on toplevelException(t;) prevents false boundary
    assertBraceMismatchErrorAtLine("2167_bodyMemberThenExtraBrace.ump", 1504, 3);
  }

  @Test
  public void braceMismatch_missingOpenBrace() {
    // Class without { — stray } is an unmatched closing brace
    assertBraceMismatchErrorAtLine("2167_missingOpenBrace.ump", 1505, 3);
  }

  @Test
public void braceMismatch_filenameUsesBasename() {
  String filename = "2167_missingOpenBrace.ump";
  parse(filename);

  for (int i = 0; i < parser.getParseResult().numberOfErrorMessages(); i++) {
    ErrorMessage em = parser.getParseResult().getErrorMessage(i);

    if (em.getErrorType().getErrorCode() == 1505) {
      Assert.assertEquals(filename, em.getPosition().getFilename());
      return;
    }
  }

  Assert.fail("Expected error 1505 in " + filename);
}

  @Test
  public void toplevelExtracode()
  {
    assertSimpleParse("001_toplevelExtracode.ump");
    Assert.assertNotNull(model.getExtraCodes());
    CodeBlock extraCode = model.getExtraCode(0);
    Assert.assertNotNull(extraCode);
    Assert.assertEquals("Day",extraCode.getName());
    String extraCppCode = extraCode.getCode("RTCpp");
    Assert.assertEquals("enum Day { MONDAY=0, FRIDAY=1, SUNDAY=2;}", extraCppCode);
  }

  @Test
  public void toplevelExtracodeNoCodeLang()
  {
    assertSimpleParse("001_toplevelExtracode_withoutCodeLang.ump");
    Assert.assertNotNull(model.getExtraCodes());
    CodeBlock extraCode = model.getExtraCode(0);
    Assert.assertNotNull(extraCode);
    String extraJavaCode = extraCode.getCode("");
    Assert.assertEquals("Day",extraCode.getName());
    Assert.assertEquals("enum Day { MONDAY=0, FRIDAY=1, SUNDAY=2;}", extraJavaCode);
  }

  @Test
  public void empty()
  {
    assertParse("001_empty.ump");
    Assert.assertEquals(0,model.numberOfUmpleClasses());
  }

  //Issue 451
  @Test
  public void extraCodeInterfaces()
  {
    assertHasWarningsParse("011_extraCodeInterfaces.ump", 1007);
  }

//Issue 451
  @Test
  public void parseInterfaceCode()
  {
	assertParse("011_extraCodeInterfaces.ump");
  }


//Issue 451b
//A continuation of issue 451, now we're trying to make it so that
//one instance of extra code in an interface doesn't gobble up the
//rest of the interface
  @Test
  public void multipleExtraCodeInterfaces()
  {
    assertParse("011_multipleExtraCodeInterfaces.ump");
  }

//Issue 451b
//The issue word for word from the website.
  @Test
  public void multipleExtraCodeDoubleDeclaration()
  {
    assertParse("011_multipleExtraCodeDoubleDeclaration.ump");
  }

  //Issue 559b
  @Test
  public void multLanguageImplementation()
  {
	  assertNoWarningsParse("015_multLanguageImplementation.ump");
	  assertNoWarningsParse("015_multLanguageImplementation2.ump");
	  assertHasWarningsParse("015_multLanguageImplementation3.ump", 49);
	  assertHasWarningsParse("015_multLanguageImplementation4.ump", 49);
	  assertHasWarningsParse("015_multLanguageImplementation5.ump", 49);
	  assertHasWarningsParse("015_multLanguageImplementation6.ump", 49);
	  assertNoWarningsParse("015_multLanguageImplementation7.ump");

  }

  //Issue 595
  @Test
  public void unknownInterface()
  {
	  assertHasWarningsParse("014_unknownInterface.ump", 39);
	  assertHasWarningsParse("014_unknownInterface2.ump", 39);

  }

  //Issue 596
  @Test
  public void interfaceBodyWithComments()
  {
	  assertHasWarningsParse("014_interfaceTest.ump", 39);
	  assertHasWarningsParse("014_interfaceTest2.ump", 39);

  }

  @Test
  public void emptyComment()
  {
	  assertParse("001_emptyComment.ump");
	  Assert.assertEquals(1, model.numberOfUmpleClasses());
  }
  
  @Test
   public void pythonStyleEmptyComment()
   {
 	  assertParse("001_pythonStyleEmptyComment.ump");
 	  Assert.assertEquals(1, model.numberOfUmpleClasses());
   }

  @Test
  public void multipleEmptyComments()
  {
	  assertParse("001_multipleEmptyComments.ump");
	  Assert.assertEquals(3, model.numberOfUmpleClasses());
  }

  @Test
  public void emptyCommentWithSpaces()
  {
	  assertParse("001_emptyCommentWithSpaces.ump");
	  Assert.assertEquals(1, model.numberOfUmpleClasses());
  }

  @Test
  public void multipleEmptyCommentsWithSpaces()
  {
	  assertParse("001_multipleEmptyCommentsWithSpaces.ump");
	  Assert.assertEquals(5, model.numberOfUmpleClasses());
  }

  @Test
  public void emptyMultiLineComment()
  {
	  assertParse("001_emptyMultiLineComment.ump");
	  Assert.assertEquals(1, model.numberOfUmpleClasses());
  }

  @Test
  public void emptyMultiLineCommentWithSpaces()
  {
	  assertParse("001_emptyMultiLineCommentWithSpaces.ump");
	  Assert.assertEquals(1, model.numberOfUmpleClasses());
  }

  @Test
  public void multipleEmptyMultiLineCommentsWithSpaces()
  {
	  assertParse("001_multipleEmptyMultiLineCommentsWithSpaces.ump");
	  Assert.assertEquals(6, model.numberOfUmpleClasses());
  }

  @Test
  public void methodDetection()
  {
	  assertParse("001_methodInlineComment.ump");
	  Assert.assertEquals(true, model.getUmpleClass(0).numberOfMethods() == 1);
  }

  @Test
  public void methodInlineComment()
  {
	  assertParse("001_methodInlineComment.ump");
	  Assert.assertEquals(1, model.getUmpleClass(0).getMethod(0).numberOfComments());
  }

  @Test
  public void methodMultilineComment()
  {
	  assertParse("001_methodMultilineComment.ump");
	  Assert.assertEquals(1, model.getUmpleClass(0).getMethod(0).numberOfComments());
  }

  @Test
  public void multipleMethodComments()
  {
	  assertParse("001_multipleMethodComments.ump");

	  // Check to see if the methods have the correct number of comments associated with them.
	  Assert.assertEquals(1, model.getUmpleClass(0).getMethod(0).numberOfComments());
	  Assert.assertEquals(2, model.getUmpleClass(0).getMethod(1).numberOfComments());
	  Assert.assertEquals(1, model.getUmpleClass(0).getMethod(2).numberOfComments());
	  Assert.assertEquals(2, model.getUmpleClass(0).getMethod(3).numberOfComments());
  }

  @Test
  public void methodBodyGenerationMultiLanguage()
  {
    assertSimpleParse("001_methodBodyGenerationMultiLanguage.ump");
    Assert.assertEquals(1, model.numberOfUmpleClasses());
    UmpleClass c = model.getUmpleClass(0);
    Assert.assertEquals(2, c.numberOfMethods());
    Method m = c.getMethod(0);

    Assert.assertEquals(false,m.getExistsInLanguage("Php"));
    Assert.assertEquals(true,m.getExistsInLanguage("Java"));
    Assert.assertEquals(false,m.getExistsInLanguage("Cpp"));

    Method m2 = c.getMethod(1);
    Assert.assertEquals(true,m2.getExistsInLanguage("Php"));
    Assert.assertEquals(true,m2.getExistsInLanguage("Java"));
    Assert.assertEquals(true,m2.getExistsInLanguage("Cpp"));
  }

  @Test
  public void codeBlockMultiLanguage()
  {
    assertSimpleParse("001_methodBodyGenerationMultiLanguage.ump");
    Assert.assertEquals(1, model.numberOfUmpleClasses());
    UmpleClass c = model.getUmpleClass(0);
    Assert.assertEquals(2, c.numberOfMethods());

    CodeBlock cb1 = c.getMethod(0).getMethodBody().getCodeblock();
    Assert.assertEquals(true, cb1.hasAnAssociatedLanguage());
    Assert.assertEquals(true,cb1.hasCode("Java"));
    Assert.assertEquals(false,cb1.hasCode("Php"));
    Assert.assertEquals(false,cb1.hasCode("Cpp"));

    CodeBlock cb2 = c.getMethod(1).getMethodBody().getCodeblock();
    Assert.assertEquals(false, cb2.hasAnAssociatedLanguage());
    Assert.assertEquals(false,cb2.hasCode("Java"));
    Assert.assertEquals(false,cb2.hasCode("Php"));
    Assert.assertEquals(false,cb2.hasCode("Cpp"));
  }

  // Native code stays trimmed; the indentation its first line had in the source is kept apart
  @Test
  public void nativeCodeFirstLineIndent()
  {
    TokenTest.assumeParserRecordsFirstLineIndent();
    assertSimpleParse("001_nativeCodeIndent.ump");
    UmpleClass a = model.getUmpleClass("A");

    CodeBlock spaces = methodNamed(a, "spaces").getMethodBody().getCodeblock();
    Assert.assertEquals("x = 1\n    if x:\n        return x", spaces.getCode("Python"));
    Assert.assertEquals("    ", spaces.getFirstLineIndent("Python"));

    CodeBlock tabs = methodNamed(a, "tabs").getMethodBody().getCodeblock();
    Assert.assertEquals("y = 2\n\t\treturn y", tabs.getCode("Python"));
    Assert.assertEquals("\t\t", tabs.getFirstLineIndent("Python"));

    // A body starting on the line of its brace, or an empty one, has no indentation of its own
    Assert.assertNull(methodNamed(a, "sameLine").getMethodBody().getCodeblock().getFirstLineIndent("Python"));
    Assert.assertNull(methodNamed(a, "empty").getMethodBody().getCodeblock().getFirstLineIndent("Python"));

    // Removing an inline mixset that opened the body leaves no first line to describe
    Assert.assertEquals("\n    b();", methodNamed(a, "mixsetFirst").getMethodBody().getCodeblock().getCode(""));
    Assert.assertNull(methodNamed(a, "mixsetFirst").getMethodBody().getCodeblock().getFirstLineIndent(""));
    Assert.assertEquals("    ", methodNamed(a, "mixsetLater").getMethodBody().getCodeblock().getFirstLineIndent(""));

    // Every language of a multi-language block, and each alternative, has its own record
    CodeBlock multi = methodNamed(a, "multi").getMethodBody().getCodeblock();
    Assert.assertEquals("      ", multi.getFirstLineIndent("Java"));
    Assert.assertEquals("      ", multi.getFirstLineIndent("Php"));
    Assert.assertEquals("        ", multi.getFirstLineIndent("Python"));
    Assert.assertNull(multi.getFirstLineIndent(""));

    CodeBlock derived = a.getAttribute("d").getCodeblock();
    Assert.assertNull(derived.getFirstLineIndent(""));
    Assert.assertEquals("      ", derived.getFirstLineIndent("Python"));

    CodeBlock injection = a.getCodeInjection(0).getSnippet();
    Assert.assertEquals("b = 2", injection.getCode("Python"));
    Assert.assertEquals("      ", injection.getFirstLineIndent("Python"));
    CodeBlock expanded = a.getCodeInjection(1).getSnippet();
    Assert.assertEquals("\n      d = 4", expanded.getCode("Python"));
    Assert.assertNull(expanded.getFirstLineIndent("Python"));

    State s1 = a.getStateMachine(0).getState(0);
    CodeBlock entry = s1.getAction(0).getCodeblock();
    Assert.assertEquals("        ", entry.getFirstLineIndent(""));
    Assert.assertEquals("          ", entry.getFirstLineIndent("Python"));
    Assert.assertEquals("         ", s1.getActivity(0).getCodeblock().getFirstLineIndent(""));

    // Extra code: a marker per target, then the code as written
    List<CodeBlock> extra = model.getUmpleClass("B").getExtraCodeBlocks();
    Assert.assertEquals(2, extra.size());
    Assert.assertEquals("TOKEN = 7", extra.get(1).getCode(""));

    // Line breaks before the first line do not count, whatever their form
    assertSimpleParse("001_nativeCodeIndentCrlf.ump");
    CodeBlock crlf = methodNamed(model.getUmpleClass("C"), "f").getMethodBody().getCodeblock();
    Assert.assertEquals("      ", crlf.getFirstLineIndent("Python"));
  }

  // Copies of a method carry its code's provenance
  @Test
  public void nativeCodeFirstLineIndentCopied()
  {
    TokenTest.assumeParserRecordsFirstLineIndent();
    assertSimpleParse("001_nativeCodeIndent.ump");
    Method original = methodNamed(model.getUmpleClass("A"), "spaces");
    Method copy = new Method(original);
    Assert.assertEquals("    ", copy.getMethodBody().getCodeblock().getFirstLineIndent("Python"));
    Assert.assertTrue(copy.getMethodBody().getCodeblock().isAuthored("Python"));

    // Replacing the text keeps its authorship but drops the indentation, which no longer applies
    CodeBlock cb = new CodeBlock(original.getMethodBody().getCodeblock());
    cb.setCode("Python", "return 0");
    Assert.assertTrue(cb.isAuthored("Python"));
    Assert.assertNull(cb.getFirstLineIndent("Python"));
    Assert.assertEquals("    ", original.getMethodBody().getCodeblock().getFirstLineIndent("Python"));
  }

  // Authored bodies: the exact slot versus the untagged fallback every language may use
  @Test
  public void authoredMethodBodies()
  {
    assertSimpleParse("001_authoredBodies.ump");
    UmpleClass a = model.getUmpleClass("A");

    Method both = methodNamed(a, "both");
    Assert.assertTrue(both.getMethodBody().getCodeblock().isAuthored(""));
    Assert.assertTrue(both.getMethodBody().getCodeblock().isAuthored("Python"));
    Assert.assertFalse(both.getMethodBody().getCodeblock().isAuthored("Java"));
    Assert.assertTrue(both.getExistsInLanguage("Java"));
    Assert.assertTrue(both.getExistsInLanguage("Php"));
    Assert.assertTrue(both.getExistsInLanguage("Python"));
    Assert.assertEquals("", both.getBodyLanguageFor("Java"));
    Assert.assertEquals("Python", both.getBodyLanguageFor("Python"));

    // The untagged placeholder of a method is not an authored body
    Method onlyPython = methodNamed(a, "onlyPython");
    Assert.assertTrue(onlyPython.getMethodBody().getCodeblock().hasCode(""));
    Assert.assertFalse(onlyPython.getMethodBody().getCodeblock().isAuthored(""));
    Assert.assertFalse(onlyPython.getExistsInLanguage("Java"));
    Assert.assertFalse(onlyPython.getExistsInLanguage("Ruby"));
    Assert.assertTrue(onlyPython.getExistsInLanguage("Python"));

    // Empty bodies that were written are authored
    Assert.assertTrue(methodNamed(a, "emptyDefault").getMethodBody().getCodeblock().isAuthored(""));
    Assert.assertTrue(methodNamed(a, "emptyDefault").getExistsInLanguage("Python"));
    Method emptyJava = methodNamed(a, "emptyJava");
    Assert.assertTrue(emptyJava.getMethodBody().getCodeblock().isAuthored("Java"));
    Assert.assertTrue(emptyJava.getExistsInLanguage("Java"));
    Assert.assertFalse(emptyJava.getExistsInLanguage("Php"));

    Method multi = methodNamed(a, "multi");
    Assert.assertTrue(multi.getExistsInLanguage("Java"));
    Assert.assertTrue(multi.getExistsInLanguage("Php"));
    Assert.assertFalse(multi.getExistsInLanguage("Python"));

    // Abstract declarations and methods made by the compiler keep existing in every language
    Method shape = methodNamed(model.getUmpleClass("C"), "shape");
    Assert.assertFalse(shape.getMethodBody().getCodeblock().hasAuthoredCode());
    Assert.assertTrue(shape.getExistsInLanguage("Java"));
    Assert.assertTrue(shape.getExistsInLanguage("Python"));
    Method size = methodNamed(model.getUmpleClass("D"), "size");
    Assert.assertTrue(size.getExistsInLanguage("Php"));
    Assert.assertTrue(size.getExistsInLanguage("Python"));

    // Main discovery uses the same rule
    List<UmpleClass> javaMains = CodeCompiler.getMainClasses(model, "Java");
    Assert.assertEquals(1, javaMains.size());
    Assert.assertEquals("B", javaMains.get(0).getName());
    List<UmpleClass> pythonMains = CodeCompiler.getMainClasses(model, "Python");
    Assert.assertEquals(2, pythonMains.size());
  }

  // Merging declarations compares exact slots: an untagged fallback is no duplicate
  @Test
  public void mergeMethodDeclarationsByExactBody()
  {
    assertHasWarningsParse("001_mergeAuthoredBodies.ump", 49);
    Assert.assertEquals(1, parser.getParseResult().numberOfErrorMessages());
    UmpleClass x = model.getUmpleClass("X");

    CodeBlock f = methodNamed(x, "f").getMethodBody().getCodeblock();
    Assert.assertEquals("return;", f.getCode(""));
    Assert.assertTrue(f.isAuthored("Java"));
    Assert.assertEquals("", f.getCode("Java"));
    Assert.assertEquals("return", f.getCode("Python"));

    CodeBlock g = methodNamed(x, "g").getMethodBody().getCodeblock();
    Assert.assertEquals("int a;", g.getCode("Java"));
    Assert.assertEquals("int b;", g.getCode(""));
    Assert.assertTrue(g.isAuthored(""));

    // A duplicate of one language of a multi-language block is disregarded with a warning
    CodeBlock h = methodNamed(x, "h").getMethodBody().getCodeblock();
    Assert.assertEquals("int c;", h.getCode("Java"));
    Assert.assertEquals("int c;", h.getCode("Php"));
  }

  // Pre and postconditions belong to their method and the body written with them (#2250)
  @Test
  public void methodContractsFollowTheirBody()
  {
    assertHasWarningsParse("001_methodContracts.ump", 49);
    UmpleClass c = model.getUmpleClass("Client");

    Method someMethod = methodNamed(c, "someMethod");
    Assert.assertEquals(1, c.getMethodPostconditions(someMethod, "Java").size());
    Assert.assertEquals("arg", c.getMethodPostconditions(someMethod, "Java").get(0).getNamedNames());
    Assert.assertSame(someMethod, c.getMethodPostconditions(someMethod, "Python").get(0).getMethod());
    Assert.assertNotSame(c.getMethodPostconditions(someMethod, "Java").get(0), c.getMethodPostconditions(someMethod, "Python").get(0));
    Assert.assertEquals(0, c.getMethodPostconditions(someMethod, "Php").size());

    // Overloads keep their own conditions
    Method fInt = null;
    Method fString = null;
    for (Method m : c.getMethods())
    {
      if (!"f".equals(m.getName())) continue;
      if ("int".equals(m.getMethodParameter(0).getType())) fInt = m; else fString = m;
    }
    Assert.assertEquals("x", c.getMethodPreconditions(fInt, "Java").get(0).getNamedNames());
    Assert.assertEquals(1, c.getMethodPreconditions(fInt, "Java").size());
    Assert.assertEquals(1, c.getMethodPreconditions(fString, "Python").size());
    Assert.assertEquals("null and s", c.getMethodPreconditions(fString, "Python").get(0).getNamedNames());

    // The condition of a disregarded duplicate body is dropped with it
    Method h = methodNamed(c, "h");
    Assert.assertEquals(1, c.getMethodPreconditions(h, "Java").size());
    Assert.assertEquals(0, c.getMethodPreconditions(h, "Php").size());

    // A condition in a multi-language block serves each of its languages; the Php duplicate is
    // disregarded while the Ruby body that came with it is taken, with its condition
    Method k = methodNamed(c, "k");
    Precondition javaAndPhp = c.getMethodPreconditions(k, "Java").get(0);
    Assert.assertSame(javaAndPhp, c.getMethodPreconditions(k, "Php").get(0));
    Assert.assertEquals(1, c.getMethodPreconditions(k, "Php").size());
    Assert.assertEquals(1, c.getMethodPreconditions(k, "Python").size());
    Assert.assertNotSame(javaAndPhp, c.getMethodPreconditions(k, "Python").get(0));
    Assert.assertEquals(1, c.getMethodPreconditions(k, "Ruby").size());
    Assert.assertSame(k, c.getMethodPreconditions(k, "Ruby").get(0).getMethod());
    Assert.assertEquals("return 6", k.getMethodBody().getCodeblock().getCode("Ruby"));

    // A declaration that fills an empty body keeps the conditions of both declarations
    Method m = methodNamed(c, "m");
    Assert.assertEquals(2, c.getMethodPreconditions(m, "Java").size());

    // Equal conditions in other alternatives or overloads are separate conditions
    Method same = methodNamed(c, "same");
    Assert.assertEquals(1, c.getMethodPreconditions(same, "Java").size());
    Assert.assertEquals(1, c.getMethodPostconditions(same, "Java").size());
    Assert.assertEquals(1, c.getMethodPreconditions(same, "Python").size());
    Assert.assertNotSame(c.getMethodPreconditions(same, "Java").get(0), c.getMethodPreconditions(same, "Python").get(0));
    for (Method limit : c.getMethods())
    {
      if ("limit".equals(limit.getName()))
      {
        Assert.assertEquals(1, c.getMethodPreconditions(limit, "Java").size());
      }
    }

    // A redeclaration without code adds its conditions (#1488); equal ones are checked once
    Method refine = methodNamed(c, "refine");
    Assert.assertEquals(2, c.getMethodPreconditions(refine, "Java").size());
    Assert.assertEquals("return a;", refine.getMethodBody().getCodeblock().getCode(""));

    // Disregarded conditions are gone from the class: preconditions f 2, h 1, k 3, m 2, same 2,
    // limit 2, refine 3; postconditions someMethod 2, same 2
    Assert.assertEquals(15, c.numberOfPreConds());
    Assert.assertEquals(4, c.numberOfPostConds());
  }

  // Extra code markers have a Python form, also when extra code comes from a trait
  @Test
  public void extraCodeMarkersPerLanguage()
  {
    assertSimpleParse("001_extraCodeMarkers.ump");
    // Other targets' markers end with the platform's line separator; Python's with "\n". The joined
    // text, whose line breaks come from the platform, is compared with "\n" breaks.
    String NL = System.getProperty("line.separator");
    List<CodeBlock> x = model.getUmpleClass("X").getExtraCodeBlocks();
    Assert.assertEquals("// line 3 001_extraCodeMarkers.ump" + NL + "  ", x.get(0).getCode(""));
    Assert.assertEquals("# line 3 001_extraCodeMarkers.ump" + NL + "  ", x.get(0).getCode("Ruby"));
    Assert.assertEquals("# line 3 \"001_extraCodeMarkers.ump\"\n", x.get(0).getCode("Python"));
    Assert.assertFalse(x.get(0).hasAuthoredCode());

    // The text every other target gets is unchanged
    Assert.assertEquals("// line 3 001_extraCodeMarkers.ump\n  TOKEN = 7", lf(extraCodeFor(model.getUmpleClass("X"), "Java")));

    // A trait's extra code is copied block by block, so each language keeps its own form
    UmpleClass y = model.getUmpleClass("Y");
    Assert.assertEquals("// line 10 001_extraCodeMarkers.ump\n  OTHER = 4\n// line 6 001_extraCodeMarkers.ump\n  LIMIT = 3", lf(extraCodeFor(y, "Java")));
    Assert.assertEquals("# line 10 001_extraCodeMarkers.ump\n  OTHER = 4\n# line 6 001_extraCodeMarkers.ump\n  LIMIT = 3", lf(extraCodeFor(y, "Ruby")));
    Assert.assertEquals("# line 10 \"001_extraCodeMarkers.ump\"\nOTHER = 4\n# line 6 \"001_extraCodeMarkers.ump\"\nLIMIT = 3", lf(extraCodeFor(y, "Python")));
    CodeBlock fromTrait = y.getExtraCodeBlocks().get(y.getExtraCodeBlocks().size() - 1);
    Assert.assertEquals("LIMIT = 3", fromTrait.getCode(""));
  }

  private static String lf(String text)
  {
    return text.replace(System.getProperty("line.separator"), "\n");
  }

  // The extra code a generator for lang gets, as ExtraCode.getExtraCode selects it
  private String extraCodeFor(UmpleClass uClass, String lang)
  {
    StringBuilder code = new StringBuilder();
    for (CodeBlock cb : uClass.getExtraCodeBlocks())
    {
      code.append(cb.hasCode(lang) ? cb.getCode(lang) : cb.getCode(""));
    }
    return code.toString();
  }

  private Method methodNamed(UmpleClass uClass, String name)
  {
    for (Method m : uClass.getMethods())
    {
      if (name.equals(m.getName())) return m;
    }
    return null;
  }



  @Test
  public void attributeInlineComment()
  {
	  assertParse("001_attributeInlineComment.ump");
	  Assert.assertEquals(1, model.getUmpleClass(0).getAttribute(0).numberOfComments());
  }

  @Test
  public void pythonStyleAttributeInlineComment()
  {
 	  assertParse("001_pythonStyleAttributeInlineComment.ump");
 	  Assert.assertEquals(1, model.getUmpleClass(0).getAttribute(0).numberOfComments());
   }
  
  @Test
  public void attributeMultilineComment()
  {
	  assertParse("001_attributeMultilineComment.ump");
	  Assert.assertEquals(1, model.getUmpleClass(0).getAttribute(0).numberOfComments());
  }

  @Test
  public void multipleAttributeComments()
  {
	  assertParse("001_multipleAttributeComments.ump");

	  // Check to see if the attributes have the correct number of comments associated with them.
	  Assert.assertEquals(1, model.getUmpleClass(0).getAttribute(0).numberOfComments());
	  Assert.assertEquals(2, model.getUmpleClass(0).getAttribute(1).numberOfComments());
	  Assert.assertEquals(1, model.getUmpleClass(0).getAttribute(2).numberOfComments());
	  Assert.assertEquals(2, model.getUmpleClass(0).getAttribute(3).numberOfComments());
  }

  @Test
  public void associationInlineComment()
  {
	  assertParse("001_associationInlineComment.ump");
	  Assert.assertEquals(1, model.getUmpleClass(0).getAssociationVariable(0).numberOfComments());
  }

  @Test
  public void pythonStyleAssociationInlineComment()
  {
 	  assertParse("001_pythonStyleAssociationInlineComment.ump");
	  Assert.assertEquals(1, model.getUmpleClass(0).getAssociationVariable(0).numberOfComments());
  }

  @Test
  public void associationMultilineComment()
  {
	  assertParse("001_associationMultilineComment.ump");
	  Assert.assertEquals(1, model.getUmpleClass(0).getAssociationVariable(0).numberOfComments());
  }

  @Test
  public void multipleAssociationComments()
  {
	  assertParse("001_multipleAssociationComments.ump");

	  // Check to see if the attributes have the correct number of comments associated with them.
	  Assert.assertEquals(1, model.getUmpleClass(0).getAssociationVariable(0).numberOfComments());
	  Assert.assertEquals(2, model.getUmpleClass(0).getAssociationVariable(1).numberOfComments());
	  Assert.assertEquals(1, model.getUmpleClass(0).getAssociationVariable(2).numberOfComments());
	  Assert.assertEquals(2, model.getUmpleClass(0).getAssociationVariable(3).numberOfComments());
  }

  @Test
  public void oneCharacterMethod()
  {
	  assertParse("001_oneCharacterMethod.ump");

	  /*
	  model.generate();
	  Collection<String> c = model.getGeneratedCode().values();
	  String generatedCode = (String)c.iterator().next();
	  System.out.println("GENERATED CODE: [" + generatedCode + "]");
	  */

	  // Ensure that a class exists, along with a method when the method name is short.
	  Assert.assertEquals(1, model.numberOfUmpleClasses());
	  Assert.assertEquals(1, model.getUmpleClass(0).numberOfMethods());
	  Assert.assertEquals("m", model.getUmpleClass(0).getMethod(0).getName());
  }

  @Test
  public void twoCharacterMethod()
  {
	  assertParse("001_twoCharacterMethod.ump");

	  /*
	  model.generate();
	  Collection<String> c = model.getGeneratedCode().values();
	  String generatedCode = (String)c.iterator().next();
	  System.out.println("GENERATED CODE: [" + generatedCode + "]");
	  */

	  // Ensure that a class exists, along with a method when the method name is short.
	  Assert.assertEquals(1, model.numberOfUmpleClasses());
	  Assert.assertEquals(1, model.getUmpleClass(0).numberOfMethods());
	  Assert.assertEquals("m1", model.getUmpleClass(0).getMethod(0).getName());
  }

  @Test
  public void internalAttributeGetterMethod()
  {
    assertSimpleParse("008_internalAttributeNotAllowedGetterMethod.ump");
    Assert.assertEquals(1, model.numberOfUmpleClasses());
    Assert.assertEquals(1, model.getUmpleClass(0).numberOfAttributes());
    Assert.assertEquals("internal", model.getUmpleClass(0).getAttribute(0).getModifier());
    Assert.assertEquals(1, model.getUmpleClass(0).numberOfMethods());
    Assert.assertEquals("getTest",model.getUmpleClass(0).getMethod(0).getName());
    Assert.assertEquals("MyOtherObject", model.getUmpleClass(0).getMethod(0).getType());
  }

  @Test
  public void languageDefault()
  {
    assertParse("001_empty.ump");
    Assert.assertEquals("Java", model.getDefaultGenerate());
  }

  @Test
  public void abstractClass()
  {
	  assertParse("032_abstractClass.ump");

	  /*
	  model.generate();
	  Collection<String> c = model.getGeneratedCode().values();
	  String generatedCode = (String)c.iterator().next();
	  System.out.println("GENERATED CODE: [" + generatedCode + "]");
	  */

	  Assert.assertEquals(true, model.getUmpleClass("Foo").getIsAbstract());
	  Assert.assertEquals(false, model.getUmpleClass("Bar").getIsAbstract());
  }

  @Test
  public void abstractMethod()
  {
    assertSimpleParse("422_abstractMethod.ump");

    Assert.assertEquals(1, model.getUmpleClass("Foome").numberOfMethods());
    Assert.assertEquals("barme", model.getUmpleClass("Foome").getMethod(0).getName());
    Assert.assertEquals(true, model.getUmpleClass("Foome").getMethod(0).getIsAbstract());
  }

  @Test
  public void abstractInheritanceClass()
  {
    assertSimpleParse("422_abstractInheritanceClass.ump");

    Assert.assertEquals(true,model.getUmpleClass("A").getIsAbstract());
    Assert.assertEquals(true,model.getUmpleClass("B").getIsAbstract());
    Assert.assertEquals(true,model.getUmpleClass("C").getIsAbstract());
    Assert.assertEquals(false,model.getUmpleClass("D").getIsAbstract());
    Assert.assertEquals(false,model.getUmpleClass("E").getIsAbstract());
  }
  
  @Test
  public void abstractClassAssociation()
  {
    assertFailedParse("422_abstractClassAssociation1.ump",80);
    assertFailedParse("422_abstractClassAssociation2.ump",80);
    assertFailedParse("422_abstractClassAssociation3.ump",80);
    assertFailedParse("422_abstractClassAssociation4.ump",80);
  }

  //Issue 1159
  @Test
  public void nestedClassCyclicInheritance() {
    assertFailedParse("422_nestedClassCyclicInheritance1.ump",11);
    assertFailedParse("422_nestedClassCyclicInheritance2.ump",12);
    assertFailedParse("422_nestedClassCyclicInheritance3.ump",12);
    assertFailedParse("422_nestedClassCyclicInheritance4.ump",12);
    assertFailedParse("422_nestedClassCyclicInheritance5.ump",11);
    assertFailedParse("422_nestedClassCyclicInheritance6.ump",12);
  }

  //Issue 1159
  @Test
  public void nestedClassMultipleInheritance() {
    assertFailedParse("422_nestedClassMultipleInheritance1.ump",34);
    assertFailedParse("422_nestedClassMultipleInheritance2.ump",34);
    assertFailedParse("422_nestedClassMultipleInheritance3.ump",34);
  }
  
  //Issue 1181
  @Test
  public void multipleClassBlockInheritance() {
    assertFailedParse("422_multipleClassBlockInheritance1.ump",34);
    assertSimpleParse("422_multipleClassBlockInheritance2.ump");
  }
 
  @Test
  public void abstractInterfaceExtends()
  {
    assertSimpleParse("423_interfaceInheritanceAbstract.ump");

    Assert.assertEquals(1,model.getUmpleInterface("I").numberOfMethods());
    Assert.assertEquals("I1",model.getUmpleInterface("I").getMethod(0).getName());
    Assert.assertEquals(1,model.getUmpleClass("A").numberOfMethods());
    Assert.assertEquals("I1",model.getUmpleClass("A").getMethod(0).getName());
    Assert.assertEquals(0,model.getUmpleClass("B").numberOfMethods());
    Assert.assertEquals(0,model.getUmpleClass("C").numberOfMethods());
    Assert.assertEquals(1,model.getUmpleClass("D").numberOfMethods());
    Assert.assertEquals("I1",model.getUmpleClass("D").getMethod(0).getName());
  }

  @Test
  public void immutableClass()
  {
    assertParse("022_immutableClass.ump");
    Assert.assertEquals(true,model.getUmpleClass("Student").isImmutable());
    Assert.assertEquals(false,model.getUmpleClass("Mentor").isImmutable());
  }

//Issue 1152
  @Test
  public void propagateImmutabilityToAllRelationships(){
    assertSimpleParse("022_propagateImmutabilityToAllRelationships.ump");
    Assert.assertEquals(false,model.getUmpleClass("URLMS").isImmutable());
    Assert.assertEquals(false,model.getUmpleClass("Staff").isImmutable());
    Assert.assertEquals(false,model.getUmpleClass("FundingAccount").isImmutable());
    Assert.assertEquals(false,model.getUmpleClass("Report").isImmutable());
    Assert.assertEquals(false,model.getUmpleClass("LabExpense").isImmutable());
    Assert.assertEquals(false,model.getUmpleClass("Equipment").isImmutable());
    Assert.assertEquals(false,model.getUmpleClass("Supply").isImmutable());
  }
  
  //Issue 559
  @Test
  public void mixin_redefiningAMethod()
  {
    assertHasWarningsParse("015_mixin_sameMethod.ump", 49);
    assertHasWarningsParse("015_mixin_sameMethod2.ump", 49);
    assertHasWarningsParse("015_mixin_sameMethod3.ump", 49);
    assertSimpleParse("015_mixin_sameMethod4.ump");
    assertHasWarningsParse("015_mixin_sameMethod5.ump", 49);
    assertHasWarningsParse("015_mixin_sameMethod6.ump", 49);
    
    //Issue 771
    //same method name, different types
    assertHasWarningsParse("015_mixin_sameMethod7.ump", 71);
    assertHasWarningsParse("015_mixin_sameMethod8.ump", 71);
    assertHasWarningsParse("015_mixin_sameMethod9.ump", 71);
    assertHasWarningsParse("015_mixin_sameMethod10.ump", 71);
    assertHasWarningsParse("015_mixin_sameMethod11.ump", 71);
  }
  
  //Issue 682
  @Test
  public void operationNotFound()
  {
    assertHasWarningsParse("1012_operationNotFound1.ump", 1012);
    assertHasWarningsParse("1014_operationNotFound1.ump", 1014);
  }
  //Issue 2023
  @Test 
  public void extraBracketsWarning()
  {
    assertHasWarningsParse("1016_ExtrabracketTest1.ump", 1016);
    assertHasWarningsParse("1016_ExtrabracketTest2.ump", 1016);
    assertHasWarningsParse("1016_ExtrabracketTest3.ump", 1016);
    assertHasWarningsParse("1016_ExtrabracketTest4.ump", 1016);
  }
  @Test
  public void validAssociationsForImmutableClass()
  {
    assertParse("022_mutableToImmutableAssocRight.ump");
    UmpleClass studentClass = model.getUmpleClass("StudentA");
    UmpleClass mentorClass = model.getUmpleClass("MentorA");
    Assert.assertFalse(studentClass.isImmutable());
    Assert.assertTrue(mentorClass.isImmutable());
    Assert.assertFalse(studentClass.getAssociationVariableFor(mentorClass).isImmutable());
    Assert.assertFalse(mentorClass.getAssociationVariableFor(studentClass).isImmutable());

    assertParse("022_mutableToImmutableAssocLeft.ump");
    studentClass = model.getUmpleClass("StudentB");
    mentorClass = model.getUmpleClass("MentorB");
    Assert.assertTrue(studentClass.isImmutable());
    Assert.assertFalse(mentorClass.isImmutable());
    Assert.assertFalse(studentClass.getAssociationVariableFor(mentorClass).isImmutable());
    Assert.assertFalse(mentorClass.getAssociationVariableFor(studentClass).isImmutable());

    assertParse("022_immutableToImmutableAssocRight.ump");
    studentClass = model.getUmpleClass("StudentC");
    mentorClass = model.getUmpleClass("MentorC");
    Assert.assertTrue(studentClass.isImmutable());
    Assert.assertTrue(mentorClass.isImmutable());
    Assert.assertTrue(studentClass.getAssociationVariableFor(mentorClass).isImmutable());
    Assert.assertTrue(mentorClass.getAssociationVariableFor(studentClass).isImmutable());

    assertParse("022_immutableToImmutableAssocLeft.ump");
    studentClass = model.getUmpleClass("StudentD");
    mentorClass = model.getUmpleClass("MentorD");
    Assert.assertTrue(studentClass.isImmutable());
    Assert.assertTrue(mentorClass.isImmutable());
    Assert.assertTrue(studentClass.getAssociationVariableFor(mentorClass).isImmutable());
    Assert.assertTrue(mentorClass.getAssociationVariableFor(studentClass).isImmutable());
  }

  @Test
  public void validAssociationsForImmutableClass_independentlyDefined()
  {
    assertParse("022_mutableToImmutableAssocRightIndependent.ump");
    UmpleClass studentClass = model.getUmpleClass("StudentA");
    UmpleClass mentorClass = model.getUmpleClass("MentorA");
    Assert.assertFalse(studentClass.isImmutable());
    Assert.assertTrue(mentorClass.isImmutable());
    Assert.assertFalse(studentClass.getAssociationVariableFor(mentorClass).isImmutable());
    Assert.assertFalse(mentorClass.getAssociationVariableFor(studentClass).isImmutable());

    assertParse("022_mutableToImmutableAssocLeftIndependent.ump");
    studentClass = model.getUmpleClass("StudentB");
    mentorClass = model.getUmpleClass("MentorB");
    Assert.assertTrue(studentClass.isImmutable());
    Assert.assertFalse(mentorClass.isImmutable());
    Assert.assertFalse(studentClass.getAssociationVariableFor(mentorClass).isImmutable());
    Assert.assertFalse(mentorClass.getAssociationVariableFor(studentClass).isImmutable());

    assertParse("022_immutableToImmutableAssocRightIndependent.ump");
    studentClass = model.getUmpleClass("StudentC");
    mentorClass = model.getUmpleClass("MentorC");
    Assert.assertTrue(studentClass.isImmutable());
    Assert.assertTrue(mentorClass.isImmutable());
    Assert.assertTrue(studentClass.getAssociationVariableFor(mentorClass).isImmutable());
    Assert.assertTrue(mentorClass.getAssociationVariableFor(studentClass).isImmutable());

    assertParse("022_immutableToImmutableAssocLeftIndependent.ump");
    studentClass = model.getUmpleClass("StudentD");
    mentorClass = model.getUmpleClass("MentorD");
    Assert.assertTrue(studentClass.isImmutable());
    Assert.assertTrue(mentorClass.isImmutable());
    Assert.assertTrue(studentClass.getAssociationVariableFor(mentorClass).isImmutable());
    Assert.assertTrue(mentorClass.getAssociationVariableFor(studentClass).isImmutable());
  }

  @Test
  public void invalidAssociationsForImmutableClass()
  {
    assertFailedParse("022_immutableClassBidirectionalAssoc.ump", new Position("022_immutableClassBidirectionalAssoc.ump",4,1,30), 17);
    assertFailedParse("022_immutableToMutableAssocLeft.ump", new Position("022_immutableToMutableAssocLeft.ump",3,1,18), 13);
    assertFailedParse("022_immutableToMutableAssocRight.ump", new Position("022_immutableToMutableAssocRight.ump",4,1,30), 13);

    assertFailedParse("022_immutableClassToAssociationClass.ump", new Position("022_immutableClassToAssociationClass.ump",13,1,106), 13);
  }

  @Test
  public void invalidAssociationsForImmutableClass_independentlyDefined()
  {
    assertFailedParse("022_immutableClassBidirectionAssocIndependent.ump", new Position("022_immutableClassBidirectionAssocIndependent.ump",13,1,78), 17);
    assertFailedParse("022_immutableToMutableAssocLeftIndependent.ump", new Position("022_immutableToMutableAssocLeftIndependent.ump",12,1,66), 13);
    assertFailedParse("022_immutableToMutableAssocRightIndependent.ump", new Position("022_immutableToMutableAssocRightIndependent.ump",12,1,66), 13);
  }

  @Test
  public void associationsForMutableClassesParseSuccessfully()
  {
    assertParse("022_mutableClassesValidAssociations.ump");
  }

  @Test
  public void classCanNotBeChangedToImmutableWithInvalidAssociations()
  {
	  assertFailedParse("022_changeClassToImmutable.ump", new Position("022_changeClassToImmutable.ump",3,1,22), 13);
  }

  @Test
  public void superclassCanNotBeChangedToImmutableWithInvalidAssociationsInSubclass()
  {
    assertFailedParse("022_changeSuperclassToImmutable.ump", new Position("022_changeSuperclassToImmutable.ump",8,5,62), 16);
  }

  @Test
  public void immutableClassMayNotContainStateMachines()
  {
    assertHasWarningsParse("022_stateMachineInImmutableClass.ump", new Position("022_stateMachineInImmutableClass.ump",13,2,128), 15);
  }

  @Test
  public void javaLanguage()
  {
    assertParse("001_javaLanguage.ump");
    Assert.assertEquals("Java", model.getDefaultGenerate());
  }

  @Test
  public void phpLanguage()
  {
    assertParse("001_phpLanguage.ump");
    Assert.assertEquals("Php", model.getDefaultGenerate());
  }

  @Test
  public void rubyLanguage()
  {
    assertParse("001_rubyLanguage.ump");
    Assert.assertEquals("Ruby", model.getDefaultGenerate());
  }

  @Test
  public void otherLanguage()
  {
    assertFailedParse("001_otherLanguage.ump", new Position("001_otherLanguage.ump", 1,0,0));
  }

  @Test
  public void outputLanguagePath()
  {
	assertParse("001_outputLanguage.ump");

    Assert.assertEquals("Ruby", model.getDefaultGenerate());
    Assert.assertEquals("blah/blah/blah", model.getDefaultGeneratePath());

    Assert.assertEquals(false, model.getGenerate(0).getOverride());
    Assert.assertEquals(false, model.getGenerate(0).getOverrideAll());

    // This test is correct, since 'generate's may be re-ordered after
    // token analysis
    Assert.assertEquals(false, model.getGenerate(1).getOverride());
    Assert.assertEquals(false, model.getGenerate(1).getOverrideAll());

    Assert.assertEquals(true, model.getGenerate(2).getOverride());
    Assert.assertEquals(false, model.getGenerate(2).getOverrideAll());
  }

  @Test
  public void outputLanguagePathOverride()
  {
	assertParse("001_outputLanguageOverride.ump");

	 Assert.assertEquals("Java", model.getDefaultGenerate());
	 Assert.assertEquals("3", model.getDefaultGeneratePath());
  }

  @Test
  public void outputLanguagePathOverrideAll()
  {
	assertParse("001_outputLanguageOverrideAll.ump");

	Assert.assertEquals("Java", model.getDefaultGenerate());
	Assert.assertEquals("4", model.getDefaultGeneratePath());
  }
  @Test
  public void namespace()
  {
    assertParse("002_namespace.ump");
    Assert.assertEquals("cruise",model.getDefaultNamespace());

  }

  @Ignore
  @Test
  public void duplicateNamespace()
  {
	  assertHasWarningsParse("002_DuplicateNamespace.ump", new Position("002_duplicateNamespace.ump",5,10,28));
  }

  @Test
  public void invalidNamespace_noName()
  {
    assertFailedParse("002_invalidNamespace_noName.ump", new Position("002_invalidNamespace_noName.ump",1,0,0));
  }

  @Test
  public void redefineNamespace()
  {
    assertHasWarningsParse("002_redefineNamespace.ump",30,0);
    assertHasWarningsParse("002_redefineNamespace.ump",30,1);
    assertNoWarningsParse("002_defaultRedefineNamespace.ump");
  }

  @Test
  public void notUsedNamespace()
  {
    assertHasWarningsParse("002_notUsedNamespace.ump", new Position("002_notUsedNamespace.ump",3,10,33),31);
    assertHasWarningsParse("002_notUsedNamespace2.ump", new Position("002_notUsedNamespace2.ump",1,10,10),31);
    assertHasWarningsParse("002_notUsedNamespace3.ump", new Position("002_notUsedNamespace3.ump",1,10,10),31);
    assertHasWarningsParse("002_notUsedNamespace4.ump", new Position("002_notUsedNamespace4.ump",3,10,34),31);
  }

  @Test
  public void noDefaultNamespace()
  {
    assertHasWarningsParse("002_noDefaultNamespace.ump",42,0);
    assertHasWarningsParse("002_noDefaultNamespace.ump",42,1);
    assertHasWarningsParse("002_noDefaultNamespace.ump",42,2);
  }

  @Test
  public void emptyClass()
  {
    assertParse("003_emptyClass.ump");
    UmpleClass aClass = model.getUmpleClass("Student");
    Assert.assertEquals("Student",aClass.getName());
    Assert.assertEquals(false,aClass.getKey().isProvided());
  }

  @Test
  public void multipleExtraCode()
  {
    assertParse("003_multipleExtraCode.ump");
    UmpleClass aClass = model.getUmpleClass("Student");
    AssertHelper.assertEqualsSafe("  blahblah"+
        System.getProperty("line.separator") + "  moreblah",aClass.getExtraCode());
  }

  @Test @Ignore
  public void constructorExtraCode()
  {
	//This test no longer makes sense, because the method is parsed as an umple method
    assertParse("003_constructorExtraCode.ump");
    UmpleClass aClass = model.getUmpleClass("Student");
     Assert.assertEquals(" public Student(String x)  {"+
         System.getProperty("line.separator") + "blah();"+
         System.getProperty("line.separator") + "  }",aClass.getExtraCode());
  }

  @Test
  public void innerClass()
  {
    assertParse("003_innerClass.ump");
    UmpleClass person = model.getUmpleClass("Person");
    Assert.assertEquals("Person",person.getName());

    UmpleClass student = model.getUmpleClass("Student");
    Assert.assertEquals(person,student.getExtendsClass());
    Assert.assertEquals("Student",student.getName());

  }

  @Test
  public void unknownClass()
  {
    assertFailedParse("003_unknownClass.ump", new Position("003_unknownClass.ump",5,9,27));
  }

  @Test
  public void commentsInClass()
  {
    assertParse("003_commentsInClass.ump");
  }

  @Test
  public void depend()
  {
    assertParse("004_depend.ump");
    UmpleClass aClass = model.getUmpleClass("Student");

    Assert.assertEquals(1,aClass.numberOfDepends());
    Assert.assertEquals("java.util.Map", aClass.getDepend(0).getName());
  }

  @Test
  public void multipleClasses()
  {
    assertParse("004_multipleClasses.ump");
    Assert.assertEquals(2,model.numberOfUmpleClasses());
  }

  @Test
  public void classAndNamespaces()
  {
    assertParse("004_multipleClassesAndNamespaces.ump");

    UmpleClass studentClass = model.getUmpleClass("Student");
    Assert.assertEquals("cruise.util",studentClass.getPackageName());

    UmpleClass mentorClass = model.getUmpleClass("Mentor");
    Assert.assertEquals("cruise.core",mentorClass.getPackageName());

  }

  @Test
  public void validClassName()
  {
    //Test to ensure that the parser will compile Classes with valid Class names.

    assertSimpleParse("042_validClassNameLowerCase.ump");//all lower case name
    assertSimpleParse("042_validClassNameUpperCase.ump");//all upper case name
    assertSimpleParse("042_validClassNameMixedCase.ump");//mixed case name
    assertSimpleParse("042_validClassNameNumber.ump");//name with numbers
    assertSimpleParse("042_validClassNameUnderscore.ump");//name with underscore
    assertSimpleParse("042_validClassNameUnderNum.ump");//name with underscore and numbers
  }

  @Test
  public void invalidClassNameStart()
  {
    //Test to ensure that the parser will not compile Classes with an invalid Class name.
    //Specifically these tests target invalid starting characters.

    assertFailedParse("042_invalidClassNameStartNum.ump", 100);//name starts with a number
    assertFailedParse("042_invalidClassNameStartUnder.ump", 100);//name starts with an underscore
    assertFailedParse("042_invalidClassNameStartExclaim.ump", 100);//name starts with an exclamation mark
    assertFailedParse("042_invalidClassNameStartAmper.ump", 100);//name starts with an ampersand
    assertFailedParse("042_invalidClassNameStartDollar.ump", 100);//name starts with a dollar sign
    assertFailedParse("042_invalidClassNameStartHash.ump", 100);//name starts with a hash sign
  }

  @Test
  public void invalidClassNamePart()
  {
    //Test to ensure that the parser will not compile Classes with an invalid Class name.
    //Specifically these tests target invalid characters in part of the name.

    assertFailedParse("042_invalidClassNamePartQuest.ump", 100);//name contains a question mark
    assertFailedParse("042_invalidClassNamePartExclaim.ump", 100);//name contains an exclamation mark
    assertFailedParse("042_invalidClassNamePartAmper.ump", 100);//name contains an ampersand
    assertFailedParse("042_invalidClassNamePartDollar.ump", 100);//name contains a dollar sign
    assertFailedParse("042_invalidClassNamePartDot.ump", 100);//name contains a period
    assertFailedParse("042_invalidClassNamePartQuote.ump", 100);//name contains quotation marks
  }


  @Test
  public void validInterfaceName()
  {
    //Test to ensure that the parser will compile Interfaces with valid names.

    assertSimpleParse("043_validInterfaceNameLowerCase.ump");//all lower case name
    assertSimpleParse("043_validInterfaceNameUpperCase.ump");//all upper case name
    assertSimpleParse("043_validInterfaceNameMixedCase.ump");//mixed case name
    assertSimpleParse("043_validInterfaceNameNumber.ump");//name with numbers
    assertSimpleParse("043_validInterfaceNameUnderscore.ump");//name with underscore
    assertSimpleParse("043_validInterfaceNameUnderNum.ump");//name with underscore and numbers
  }

  @Test
  public void invalidInterfaceNameStart()
  {
    //Test to ensure that the parser will not compile Interfaces with an invalid name.
    //Specifically these tests target invalid starting characters.

    assertFailedParse("043_invalidInterfaceNameStartNum.ump", 110);//name starts with a number
    assertFailedParse("043_invalidInterfaceNameStartUnder.ump", 110);//name starts with an underscore
    assertFailedParse("043_invalidInterfaceNameStartExclaim.ump", 110);//name starts with an exclamation mark
    assertFailedParse("043_invalidInterfaceNameStartAmper.ump", 110);//name starts with an ampersand
    assertFailedParse("043_invalidInterfaceNameStartDollar.ump", 110);//name starts with a dollar sign
    assertFailedParse("043_invalidInterfaceNameStartHash.ump", 110);//name starts with a hash sign
  }

  @Test
  public void invalidInterfaceNamePart()
  {
    //Test to ensure that the parser will not compile Interfaces with an invalid name.
    //Specifically these tests target invalid characters in part of the name.

    assertFailedParse("043_invalidInterfaceNamePartQuest.ump", 110);//name contains a question mark
    assertFailedParse("043_invalidInterfaceNamePartExclaim.ump", 110);//name contains an exclamation mark
    assertFailedParse("043_invalidInterfaceNamePartAmper.ump", 110);//name contains an ampersand
    assertFailedParse("043_invalidInterfaceNamePartDollar.ump", 110);//name contains a dollar sign
    assertFailedParse("043_invalidInterfaceNamePartDot.ump", 110);//name contains a period
    assertFailedParse("043_invalidInterfaceNamePartQuote.ump", 110);//name contains quotation marks
  }

  @Test
  public void warningClassNameCapitalLetter()
  { // Test to make sure a warning is generated when a class name does not start with a capital letter
    assertHasWarningsParse("043_warningClassNameNotCapital.ump", 101);
  }

  @Test
  public void warningClassNamesDifferOnlyByCase107()
  {
    assertHasWarningsParse("2521_classNamesDifferOnlyByCase.ump", new Position("2521_classNamesDifferOnlyByCase.ump", 3, 0, 25), 107);
    Assert.assertEquals(1, parser.getParseResult().numberOfErrorMessages());
    Assert.assertEquals("Two or more classes or interfaces have the same characters but differ only in case: PinG, Ping. This can increase the risk of defects.",
      parser.getParseResult().getErrorMessage(0).getFormattedMessage());
  }

  // A class and an interface generate files that overwrite each other; the warning points at the later one
  @Test
  public void warningClassThenInterfaceNamesDifferOnlyByCase107()
  {
    String file = "2521_classInterfaceNamesDifferOnlyByCase.ump";
    assertHasWarningsParse(file, new Position(file, 2, 0, 14), 107);
    Assert.assertEquals(1, parser.getParseResult().numberOfErrorMessages());
    Assert.assertEquals("Two or more classes or interfaces have the same characters but differ only in case: Ping, PING. This can increase the risk of defects.",
      parser.getParseResult().getErrorMessage(0).getFormattedMessage());
  }

  @Test
  public void warningInterfaceThenClassNamesDifferOnlyByCase107()
  {
    String file = "2521_interfaceClassNamesDifferOnlyByCase.ump";
    assertHasWarningsParse(file, new Position(file, 2, 0, 18), 107);
    Assert.assertEquals(1, parser.getParseResult().numberOfErrorMessages());
    Assert.assertEquals("Two or more classes or interfaces have the same characters but differ only in case: PING, Ping. This can increase the risk of defects.",
      parser.getParseResult().getErrorMessage(0).getFormattedMessage());
  }

  @Test
  public void warningAttributeNamesDifferOnlyByCase107()
  {
    String file = "2521_attributeNamesDifferOnlyByCase.ump";
    assertHasWarningsParse(file, 107);
    ParseResult result = parser.getParseResult();
    Assert.assertEquals(2, result.numberOfErrorMessages());
    Assert.assertEquals("Two or more attributes in class Ping have the same characters but differ only in case: apple, apPle. This can increase the risk of defects.",
      result.getErrorMessage(0).getFormattedMessage());
    Assert.assertEquals(new Position(file, 3, 2, 24), result.getErrorMessage(0).getPosition());
    // class X is declared twice; its attributes are compared as one class
    Assert.assertEquals(107, result.getErrorMessage(1).getErrorType().getErrorCode());
    Assert.assertEquals(new Position(file, 11, 2, 69), result.getErrorMessage(1).getPosition());
  }

  // Reported once, in the subclass that introduces the clash, and not again in its own subclass,
  // which only refines the attribute, or in the unrelated class Course
  @Test
  public void warningInheritedAttributeNamesDifferOnlyByCase107()
  {
    String file = "2521_inheritedAttributeNamesDifferOnlyByCase.ump";
    assertHasWarningsParse(file, new Position(file, 7, 2, 62), 107);
    Assert.assertEquals(1, parser.getParseResult().numberOfErrorMessages());
    Assert.assertEquals("Two or more attributes in class Student have the same characters but differ only in case: fullname, fullName. This can increase the risk of defects.",
      parser.getParseResult().getErrorMessage(0).getFormattedMessage());
  }

  // An attribute applied from a trait keeps its position in the trait
  @Test
  public void warningTraitAttributeNamesDifferOnlyByCase107()
  {
    String file = "2521_traitAttributeNamesDifferOnlyByCase.ump";
    assertHasWarningsParse(file, new Position(file, 2, 2, 16), 107);
    Assert.assertEquals(1, parser.getParseResult().numberOfErrorMessages());
    Assert.assertEquals("Two or more attributes in class Person have the same characters but differ only in case: fullName, fullname. This can increase the risk of defects.",
      parser.getParseResult().getErrorMessage(0).getFormattedMessage());
  }

  // The comparator attribute generated for a sorted association is placed at the association
  @Test
  public void warningSortedAssociationAttributeNamesDifferOnlyByCase107()
  {
    String file = "2521_sortedAssociationNamesDifferOnlyByCase.ump";
    assertHasWarningsParse(file, new Position(file, 3, 2, 41), 107);
    Assert.assertEquals(1, parser.getParseResult().numberOfErrorMessages());
    Assert.assertEquals("Two or more attributes in class Academy have the same characters but differ only in case: registrantspriority, registrantsPriority. This can increase the risk of defects.",
      parser.getParseResult().getErrorMessage(0).getFormattedMessage());
  }

  // Same letters in unrelated classes, and a class declared twice, are not a clash
  @Test
  public void noWarningNamesDifferOnlyByCase107()
  {
    assertNoWarningsParse("2521_namesDifferOnlyByCaseNone.ump");
  }

  @Test
  public void warningInterfaceNameCapitalLetter()
  { // Test to make sure a warning is generated when an interface name does not start with a capital letter
    assertHasWarningsParse("043_warningInterfaceNameNotCapital.ump", 111);
  }

  @Test
  public void duplicateConstantNameInterface()
  { // Test to make sure that a duplicate constant name in an interface throws a warning
    assertFailedParse("044_duplicateConstantNameInInterface.ump", 112);
  }

  @Test
  public void warningConstantDeprecated()
  { // Ensures that a warning is thrown when deprecated keyword constant is used in an interface
    assertHasWarningsParse("044_constantDeprecatedInterface.ump", 901);
  }

  @Test
  public void warningUninitializedConstInterface()
  { // Ensures that a warning is thrown when a constant isn't initialized in an interface
    assertHasWarningsParse("044_uninitializedConstInterface.ump", 35);
  }

  @Test
  public void warningUninitializedConstClass()
  { // Ensures that a warning is thrown when deprecated keyword constant isn't initialized in a class
    assertHasWarningsParse("044_uninitializedConstClass.ump", 35);
  }

  @Test
  public void warningUninitializedConstObjectInterface()
  { // Ensures an error is thrown when a constant that isn't of a default Umple data type isn't initialized in an interface
    assertFailedParse("044_uninitializedConstObjectInterface.ump", 37);
  }

  @Test
  public void warningUninitializedConstObjectClass()
  { // Ensures an error is thrown when a constant that isn't of a default Umple data type isn't initialized in a class
    assertFailedParse("044_uninitializedConstObjectClass.ump", 37);
  }

  @Test
  public void referencedPackages()
  {
    assertParse("004_referencedPackages.ump");

    UmpleClass studentClass = model.getUmpleClass("Student");
    String[] referenced = studentClass.getNamespaces();
    Assert.assertEquals(1,referenced.length);
    Assert.assertEquals("anotherExample", referenced[0]);

    UmpleClass mentorClass = model.getUmpleClass("Mentor");
    referenced = mentorClass.getNamespaces();
    Assert.assertEquals(1,referenced.length);
    Assert.assertEquals("example", referenced[0]);
  }

  @Test
  public void isA_OnlyOne()
  {
	//ie. isA Y;
    assertParse("007_isA_OnlyOne.ump");
    UmpleClass aClass = model.getUmpleClass("Student");
    Assert.assertEquals("Person",aClass.getExtendsClass().getName());
    Assert.assertEquals(false,aClass.isRoot());
  }

  @Test
  public void isA_MultipleTimesInTheSameLine()
  {
	//ie. isA Y, isA Z;
    assertParse("007_isA_MultipleTimesInTheSameLine.ump");
    UmpleClass aClass = model.getUmpleClass("Student");
    Assert.assertEquals("Person",aClass.getExtendsClass().getName());
    Assert.assertEquals("Worker",aClass.getParentInterface(0).getName());
    Assert.assertEquals(false,aClass.isRoot());
  }

  @Test
  public void isA_ListForm()
  {
    assertParse("007_isA_ListForm.ump");
    UmpleClass aClass = model.getUmpleClass("Student");
    Assert.assertEquals("Person",aClass.getExtendsClass().getName());
    Assert.assertEquals("Worker",aClass.getParentInterface(0).getName());
    Assert.assertEquals(false,aClass.isRoot());
  }

  @Test
  public void implementsInterface()
  {
    assertParse("007_implements.ump");
    UmpleClass aClass = model.getUmpleClass("Student");
    Assert.assertEquals("IStudent",aClass.getParentInterface(0).getName());
  }

  @Test
  public void isA_MultipleInterfaces()
  {
    assertParse("007_isAMultipleInterfaces.ump");
    UmpleClass aClass = model.getUmpleClass("Student");

    Assert.assertEquals("IStudent",aClass.getParentInterface(0).getName());
    Assert.assertEquals("IPerson",aClass.getParentInterface(1).getName());
    Assert.assertEquals("IMan",aClass.getParentInterface(2).getName());
  }

  @Test
  public void isA_MultipleInterfacesAndClasses()
  {
    assertParse("007_isAMultipleInterfacesAndClasses.ump");
    UmpleClass aClass = model.getUmpleClass("Student");
    // EXTENDS
    Assert.assertEquals("Human",aClass.getExtendsClass().getName());
    // IMPLEMENTS
    Assert.assertEquals("IStudent",aClass.getParentInterface(0).getName());
    Assert.assertEquals("IPerson",aClass.getParentInterface(1).getName());
    Assert.assertEquals("IMan",aClass.getParentInterface(2).getName());
    // Root?
    Assert.assertEquals(false,aClass.isRoot());
  }

  @Test
  public void isA_MultipleInterfacesAndClassesV2()
  {
    assertParse("007_isAMultipleInterfacesAndClassesV2.ump");
    UmpleClass aClass = model.getUmpleClass("Student");
    // EXTENDS
    Assert.assertEquals("Human",aClass.getExtendsClass().getName());
    // IMPLEMENTS
    Assert.assertEquals("IStudent",aClass.getParentInterface(0).getName());
    Assert.assertEquals("IPerson",aClass.getParentInterface(1).getName());
    Assert.assertEquals("IMan",aClass.getParentInterface(2).getName());
    // Root?
    Assert.assertEquals(false,aClass.isRoot());
  }

	@Test
  public void multiple_Class_Inheritance()
  {
		assertFailedParse("007_isA_MultipleInher.ump", 34);
  }
	@Test
	  public void Singleton_Class_Extended()
  {
		assertFailedParse("007_singleton_extended.ump", 40);
		assertFailedParse("007_singleton_extended2.ump", 40);
  }
	@Test
  public void singleIsA_MultipleClass_Inheritance()
  {
		assertFailedParse("007_single_isA.ump", 34);
  }

	@Test
  public void multipleIsA_MultipleClass_Inheritance()
  {
		assertFailedParse("007_isA_MultipleInheritance_MultipleIsA.ump", 34);
  }

  @Test
  public void isA_SimpleCycle()
  {
    assertFailedParse("007_isA_SimpleCycle.ump", new Position("007_isA_SimpleCycle.ump",3,6,22));
  }
  
  @Test
  public void isA_SimpleCycle_WithKey()
  {
	  assertFailedParse("007_isA_SimpleCycle_WithKey.ump", new Position("007_isA_SimpleCycle_WithKey.ump",5,6,48));
  }

  @Test
  public void isA_ComplexCycle()
  {
    assertFailedParse("007_isA_ComplexCycle.ump", new Position("007_isA_ComplexCycle.ump",3,6,22));
  }
  
  @Test
  public void isA_ComplexCycle_WithKey()
  {
    assertFailedParse("007_isA_ComplexCycle_WithKey.ump", new Position("007_isA_ComplexCycle_WithKey.ump",4,6,39));
  }

  @Test
  public void is_A_SimpleCycle_Interface()
  {
	  assertFailedParse ("007_isA_SimpleCycle_Interface.ump", 11);
  }

  @Test
  public void is_A_ComplexCycle_Interface()
  {
	  assertFailedParse ("007_isA_ComplexCycle_Interface.ump", 12);
  }


  @Test
  public void isA_Grouped()
  {
    assertParse("007_isAGrouped.ump");
    UmpleClass aClass = model.getUmpleClass("Student");
    Assert.assertEquals("Person",aClass.getExtendsClass().getName());
    Assert.assertEquals(false,aClass.isRoot());
  }

  @Test
  public void singleton()
  {
    assertParse("007_singleton.ump");
    UmpleClass aClass = model.getUmpleClass("Airline");
    Assert.assertEquals(true,aClass.getIsSingleton());
  }

  @Test
  public void is_A_NonExistingExtendsClass(){
	assertHasWarningsParse("007_isANonExistingSuperClass.ump", 33);
	assertHasWarningsParse("007_isANonExistingSuperClass2.ump", 33);
	assertHasWarningsParse("007_isANonExistingSuperClass3.ump", 33);
	assertHasWarningsParse("007_isANonExistingSuperClass4.ump", 33);
  }

  @Test
  public void singletonAttributeNotLazy()
  {
	assertHasWarningsParse("007_singletonAttributeNotLazy.ump", new Position("007_singletonAttributeNotLazy.ump",3,1,29));
  }

  @Test
  public void singletonWithConst()
  {
	assertNoWarningsParse("007_singletonWithConst.ump");
  }

  @Test
  public void isAttributeLazyRedundant()
  {
	assertHasWarningsParse("007_isAttributeLazyRedundant.ump", 3);
  }

  @Test
  public void isABlahAttribute()
  {
    assertParse("008_isABlahAttribute.ump");
    UmpleClass aClass = model.getUmpleClass("Student");
    Attribute variable = aClass.getAttribute("isActNow");
    Assert.assertEquals("isActNow", variable.getName());
    Assert.assertEquals(false, variable.getIsList());
  }

  @Test
  public void attribute_simple()
  {
    assertParse("008_simpleAttribute.ump");
    UmpleClass aClass = model.getUmpleClass("Student");
    Attribute variable = aClass.getAttribute("number");
    Assert.assertEquals("number", variable.getName());
    Assert.assertEquals(false, variable.getIsList());
  }

  @Test
  public void attribute_list()
  {
    assertParse("008_listAttribute.ump");
    UmpleClass aClass = model.getUmpleClass("Token");
    Attribute variable = aClass.getAttribute("name");
    Assert.assertEquals("name", variable.getName());
    Assert.assertEquals("String", variable.getType());
    Assert.assertEquals(true, variable.getIsList());

    Attribute blah = aClass.getAttribute("blah");
    Assert.assertEquals("blah", blah.getName());
    Assert.assertEquals("String", blah.getType());
    Assert.assertEquals(true, blah.getIsList());
  }

  @Test
  public void attribute_derived()
  {
    assertParse("008_derivedAttribute.ump");

    UmpleClass aClass = model.getUmpleClass("Position");
    Attribute variable = aClass.getAttribute("perimeter");
    Assert.assertEquals("perimeter", variable.getName());
    Assert.assertEquals("Integer", variable.getType());
    Assert.assertEquals(false, variable.getIsList());
    Assert.assertEquals("2*l + 2*w",variable.getValue());
    Assert.assertEquals(true, variable.getIsDerived());

    variable = aClass.getAttribute("l");
    Assert.assertEquals("l", variable.getName());
    Assert.assertEquals("Integer", variable.getType());
    Assert.assertEquals(false, variable.getIsList());
    Assert.assertEquals(false, variable.getIsDerived());

  }

  @Test
  public void attribute_defaultedWithoutAValue()
  {
    assertFailedParse("008_defaultWithoutValue.ump", new Position("008_defaultWithoutValue.ump",4,2,19));
  }

  @Test
  public void association_attribute()
  {
    assertParse("008_associationAttribute.ump");
    UmpleClass aClass = model.getUmpleClass("Token");
    Attribute variable = aClass.getAttribute("startPosition");
    Assert.assertEquals("startPosition", variable.getName());
    Assert.assertEquals("Position", variable.getType());
  }

  @Test @Ignore
  public void complexClassWithAssociationsCannotBeAttribute()
  {
    assertFailedParse("008_complexAttribute.ump", new Position(5,2,10));
  }

  @Test
  public void attribute_Type()
  {
    assertParse("008_typeAttribute.ump");
    UmpleClass aClass = model.getUmpleClass("Student");
    Attribute variable;

    variable = aClass.getAttribute("name");
    Assert.assertEquals("name", variable.getName());
    Assert.assertEquals("Integer", variable.getType());

    variable = aClass.getAttribute("name2");
    Assert.assertEquals("name2", variable.getName());
    Assert.assertEquals("String", variable.getType());

    variable = aClass.getAttribute("name3");
    Assert.assertEquals("name3", variable.getName());
    Assert.assertEquals("Time", variable.getType());

    variable = aClass.getAttribute("name4");
    Assert.assertEquals("name4", variable.getName());
    Assert.assertEquals("Date", variable.getType());

    variable = aClass.getAttribute("name5");
    Assert.assertEquals("name5", variable.getName());
    Assert.assertEquals("Double", variable.getType());
  }

  @Test
  public void attribute_ContainerType()
  {
    assertHasWarningsParse("276_AttributeTypeAngleBrackets.ump", 46);
  }

  @Test
  public void attribute_Unique()
  {
    assertParse("008_uniqueAttribute.ump");
    Attribute number = model.getUmpleClass("Student").getAttribute("number");
    Assert.assertTrue(number.getIsUnique());
  }

  @Test
  public void attributeConflictImmutableAndAutounique()
  {
    assertFailedParse("008_attributeConflictImmutableAutounique.ump", 38);
  }
  @Test
  public void methodConflictWithAutoGeneratedGetterAndSetterAndNoUserGeneratedMethodBody()
  {
    assertHasWarningsParse("001_methodConflictWithAutoGeneratedGetterAndSetterAndNoUserGeneratedMethodBody.ump", 1009);

    //Issue 567
    assertHasWarningsParse("001_duplicatedGeneratedMethodAndNoUserGeneratedMethodBody.ump", 1009);
  }
  
  @Test
  public void autoGeneratedGetterAndSetter()
  {
    assertHasWarningsParse("001_methodconflictWithAutoGeneratedGetterAndSetterAndHasUserGeneratedMethodBody.ump",1009);

    assertHasWarningsParse("001_duplicatedGeneratedMethodAndHasUserGeneratedMethodBody.ump",1009);
  }

  @Test
  public void attribute_assignedValue()
  {
    assertParse("008_assignedValueAttribute.ump");
    UmpleClass aClass = model.getUmpleClass("Student");
    UmpleVariable variable;

    variable = aClass.getAttribute("s");
    Assert.assertEquals("\"s\"", variable.getValue());

    variable = aClass.getAttribute("s2");
    Assert.assertEquals("\"s2\"", variable.getValue());
  }

  @Test
  public void attribute_autounique()
  {
    assertParse("008_autouniqueAttribute.ump");

    UmpleClass aClass = model.getUmpleClass("Student");
    Attribute variable = aClass.getAttribute("id");
    Assert.assertEquals(true,variable.getIsAutounique());
    Assert.assertEquals("Integer",variable.getType());
  }

  @Test
  public void attributeComplexAssigned()
  {
    assertParse("008_complexAssignedAttribute.ump");

    UmpleClass aClass = model.getUmpleClass("Student");
    Attribute variable = aClass.getAttribute("t");
    Assert.assertEquals("new Time(\"now\")",variable.getValue());
  }

  @Test @Ignore
  public void attributeFixml()
  {
    assertParse("008_fixmlAttribute.ump");

    UmpleClass aClass = model.getUmpleClass("Student");
    Attribute variable = aClass.getAttribute("capacity");
    Assert.assertEquals("\"31\"",variable.getValue());
  }

  @Test
  public void invalidClassKeyword()
  {
	  assertFailedParse("109_badClassKeyWord.ump", 1503);
  }

  @Test
  public void attributeInvalidName()
  {
	  assertFailedParse("008_invalidAttributeName.ump", 130);
	  assertFailedParse("008_attributeNumericalFirstCharacter.ump", 130);
	  assertSimpleParse("008_attributeUnderscoreFirstChar.ump");
  }
  @Test
  public void attributeProperNamingStyle()
  {
	  assertHasWarningsParse("008_attributeUpperFirstChar.ump", 131);
          assertSimpleParse("008_constAttributeUpperFirstChar.ump");
  }
  
  //Issue-322
  @Test
  public void internalConst(){
    assertSimpleParse("008_internalConst.ump");
  }

  @Test
  public void TypeValueMismatchWarning()
  {
    assertHasWarningsParse("008_attributeTypeValueMismatch.ump",141);
    assertHasWarningsParse("008_attributeTypeValueMismatch2.ump",141);
  }

  @Test
  public void attributeLooksLikeAssociation()
  {
	  assertFailedParse("008_attributeContainsDoubleDash.ump", 132);
	  assertFailedParse("008_attributeContainsDoublePeriod.ump", 132);
	  //assertFailedParse("008_attributeContainsStar.ump", 132);
	  //assertFailedParse("008_attributeContainsArrow.ump", 132); // Obslete
  }

  @Test
  public void attributeInvalidTypeName()
  {
	  assertFailedParse("008_attributeInvalidType.ump", 140);
	  assertFailedParse("008_attributeAllNumericType.ump", 140);
  }

  @Test
  // test to make sure none of the attributes in a class share their name with attributes
  // in a superclass.
  public void attributeSharedName()
  {
	  assertHasWarningsParse("429_sharedAttributeName.ump",44);
	  assertHasWarningsParse("429_sharedAttributeName_ML.ump",44);

  	  //Issue 587
  	  assertHasWarningsParse("429_sharedAttributeName_MultCases1.ump", 44);
  	  assertHasWarningsParse("429_sharedAttributeName_WrongTypes.ump", 44);
  	  assertNoWarningsParse("429_sharedAttributeName_Refinements.ump");

  }
  @Test
  public void ReqSameNameCombine1()
  {
	  assertHasWarningsParse("450_ReqSameWarning.ump", 402);
  }
  @Test
  public void ReqSameNameCombine2()
  {
          assertNoWarningsParse("450_ReqSameOneBlank.ump");
  }
  @Test
  public void ReqSameNameCombine3()
  {
          assertNoWarningsParse("450_ReqSameNolang.ump");
  }
  @Test
  public void ReqSameNameCombine4()
  {
          assertNoWarningsParse("450_ReqSameLang.ump");
  }
  
  @Test
  public void ImplementsPrecedeReq1()
  {
	  assertHasWarningsParse("451_ReqMismatch401Warning.ump", 401);
  }
  @Test
  public void ImplementsPrecedeReq2()
  {
  
  	assertHasWarningsParse("451_ReqMismatch401WarningModified.ump", 401);
  }
  @Test
  public void ImplementsPrecedeReq3()
  {
  
  	  assertNoWarningsParse("451_ReqNoWarning.ump");
  }
  @Test
  public void ImplementsPrecedeReq4()
  {
  	  assertNoWarningsParse("451_Req2Combination1.ump");
  }
  @Test
  public void ImplementsPrecedeReq5()
  {
          assertNoWarningsParse("451_Req2Combination2.ump");
  }
  @Test
  public void ImplementsPrecedeReq6()
  {
          assertNoWarningsParse("451_Req2Combination3.ump");
  }
  @Test
  public void ImplementsPrecedeReq7()
  {
          assertNoWarningsParse("451_ReqAssociation.ump");
  }
  @Test
  public void ImplementsPrecedeReq8()
  {
          assertNoWarningsParse("451_ReqClassCombination.ump");
  }
  @Test
  public void ImplementsPrecedeReq9()
  {
          assertNoWarningsParse("451_ReqMixset.ump");
  }
  @Test
  public void ImplementsPrecedeReq10()
  {
          assertNoWarningsParse("451_ReqMixsetCombination1.ump");
  }
  @Test
  public void ImplementsPrecedeReq11()
  {
          assertNoWarningsParse("451_ReqMixsetCombination2.ump");
  }
  @Test
  public void ImplementsPrecedeReq12()
  {
          assertNoWarningsParse("451_ReqMixsetNoUse.ump"); 
  }
  @Test
  public void ImplementsPrecedeReq13()
  {
          assertNoWarningsParse("451_Req2Combination3Modified.ump");
  }
  @Test
  public void ImplementsPrecedeReq14()
  {
          assertNoWarningsParse("451_Req2Combination1Modified.ump");
  }
  @Test
  public void ImplementsPrecedeReq15()
  {
          assertNoWarningsParse("451_ReqAssociationModified.ump");
  }
  @Test
  public void ImplementsPrecedeReq16()
  {
          assertNoWarningsParse("451_ReqMixsetClassOutside.ump");
  }
  @Test
  public void ImplementsPrecedeReq17()
  {
          assertNoWarningsParse("451_ReqMixsetOutputGenerated.ump");
  }
  // implementsReq at top level before interface
  @Test
  public void ReqInterface()
  {
    assertNoWarningsParse("451_ReqInterface.ump");
  }
  @Test
  public void ReqInterfaceNoLeakage()
  {
    assertNoWarningsParse("451_ReqInterfaceNoLeakage.ump");
  }
  // implementsReq at top level before associationClass
  @Test
  public void ReqAssociationClass()
  {
    assertNoWarningsParse("451_ReqAssociationClass.ump");
  }
  @Test
  public void ReqAssociationClassNoLeakage()
  {
    assertNoWarningsParse("451_ReqAssociationClassNoLeakage.ump");
  }
  // implementsReq at top level before trait
  @Test
  public void ReqTrait()
  {
    assertNoWarningsParse("451_ReqTrait.ump");
  }
  @Test
  public void ReqTraitNoLeakage()
  {
    assertNoWarningsParse("451_ReqTraitNoLeakage.ump");
  }
  // implementsReq at top level before enum
  @Test
  public void ReqEnum()
  {
    assertNoWarningsParse("451_ReqEnum.ump");
  }
  @Test
  public void ReqEnumNoLeakage()
  {
    assertNoWarningsParse("451_ReqEnumNoLeakage.ump");
  }
  // implementsReq at top level before top-level state machine definition
  @Test
  public void ReqTopLevelStateMachine()
  {
    assertNoWarningsParse("451_ReqTopLevelSM.ump");
  }
  @Test
  public void ReqTopLevelStateMachineNoLeakage()
  {
    assertNoWarningsParse("451_ReqTopLevelSMNoLeakage.ump");
  }
  // implementsReq inside mixset before structural elements
  @Test
  public void ReqInsideMixset()
  {
    assertNoWarningsParse("451_ReqInsideMixset.ump");
  }
  @Test
  public void ReqInsideMixsetTrait()
  {
    assertNoWarningsParse("451_ReqInsideMixsetTrait.ump");
  }
  @Test
  public void ReqInsideMixsetInterface()
  {
    assertNoWarningsParse("451_ReqInsideMixsetInterface.ump");
  }
  @Test
  public void ReqInsideMixsetEnum()
  {
    assertNoWarningsParse("451_ReqInsideMixsetEnum.ump");
  }
  @Test
  public void ReqInsideMixsetAssocClass()
  {
    assertNoWarningsParse("451_ReqInsideMixsetAssocClass.ump");
  }
  @Test
  public void ReqInsideMixsetSM()
  {
    assertNoWarningsParse("451_ReqInsideMixsetSM.ump");
  }
  @Test
  public void ReqInsideMixsetAssocBlock()
  {
    assertNoWarningsParse("451_ReqInsideMixsetAssocBlock.ump");
  }
  @Test
  public void ReqInsideMixsetReq()
  {
    assertNoWarningsParse("451_ReqInsideMixsetReq.ump");
  }
  // implementsReq at top level before top-level association block
  @Test
  public void ReqTopLevelAssociation()
  {
    assertNoWarningsParse("451_ReqTopLevelAssociation.ump");
  }
  @Test
  public void ReqTopLevelAssociationNoLeakage()
  {
    assertNoWarningsParse("451_ReqTopLevelAssociationNoLeakage.ump");
  }
  //implementsReq inside a top-level association block
  @Test
  public void ReqInsideAssociationBlock()
  {
    assertNoWarningsParse("451_ReqInsideAssociationBlock.ump");
  }
  //implementsReq before a req statement (requirement decomposition)
  @Test
  public void ReqBeforeReqStatement()
  {
    assertNoWarningsParse("451_ReqBeforeReqStatement.ump");
  }
  @Test
  public void ReqBeforeReqStatementNoLeakage()
  {
    assertNoWarningsParse("451_ReqBeforeReqStatementNoLeakage.ump");
  }
  //implementsReq inside a class before a nested inner class
  @Test
  public void ReqInnerClass()
  {
    assertNoWarningsParse("451_ReqInnerClass.ump");
  }
  //Issue 2377 (User Story)
  //Issue 2098
  @Test
  public void ImplementsReqState()
  {
          assertNoWarningsParse("451_ReqState.ump");
  }
  //Issue 2098
  @Test
  public void ImplementsReqTransition()
  {
          assertNoWarningsParse("451_ReqTransition.ump")	;
  }
  //Issue 2098
  @Test
  public void ImplementsReqStateMachineNoLeakage()
  {
          assertNoWarningsParse("451_ReqStateMachineNoLeakage.ump")	;
  }
  //Issue 2098
  @Test
  public void ImplementsReqStateMachineMultiple()
  {
          assertNoWarningsParse("451_ReqStateMachineMultiple.ump")	;
  }

  //Issue 2098
  @Test
  public void testReqActionEntry()
  {
          assertNoWarningsParse("451_ReqActionEntry.ump");
  }

  //Issue 2098
  @Test
  public void testReqActionExit()
  {
          assertNoWarningsParse("451_ReqActionExit.ump");
  }

  //Issue 2098
  @Test
  public void testReqActivityDo()
  {
          assertNoWarningsParse("451_ReqActivityDo.ump");
  }

  //Issue 2098
  @Test
  public void testReqSubstate()
  {
          assertNoWarningsParse("451_ReqSubstate.ump");
  }

  //Issue 2098
  @Test
  public void testReqActionEntryNoLeakage()
  {
    boolean answer = parseWarnings("451_ReqActionEntryNoLeakage.ump");
    Assert.assertEquals(true, answer);
    Assert.assertEquals(true, parser.getParseResult().getErrorMessages().isEmpty());

    State state1 = model.getUmpleClass("X").getStateMachine(0).getState(0);
    State state2 = model.getUmpleClass("X").getStateMachine(0).getState(1);

    Assert.assertEquals(1, state1.numberOfActions());
    Assert.assertEquals(1, state2.numberOfActions());

    Assert.assertEquals(1, state1.getAction(0).numberOfReqImplementations());
    Assert.assertEquals(0, state2.getAction(0).numberOfReqImplementations());
  }

  //Issue 2098
  @Test
  public void testReqActivityDoNoLeakage()
  {
    boolean answer = parseWarnings("451_ReqActivityDoNoLeakage.ump");
    Assert.assertEquals(true, answer);
    Assert.assertEquals(true, parser.getParseResult().getErrorMessages().isEmpty());

    State state1 = model.getUmpleClass("X").getStateMachine(0).getState(0);
    State state2 = model.getUmpleClass("X").getStateMachine(0).getState(1);

    Assert.assertEquals(1, state1.numberOfActivities());
    Assert.assertEquals(1, state2.numberOfActivities());

    Assert.assertEquals(1, state1.getActivity(0).numberOfReqImplementations());
    Assert.assertEquals(0, state2.getActivity(0).numberOfReqImplementations());
  }

  //Issue 2098
  @Test
  public void testReqSubstateNoLeakage()
  {
    boolean answer = parseWarnings("451_ReqSubstateNoLeakage.ump");
    Assert.assertEquals(true, answer);
    Assert.assertEquals(true, parser.getParseResult().getErrorMessages().isEmpty());

    State parent = model.getUmpleClass("X").getStateMachine(0).getState(0);
    Assert.assertEquals(1, parent.numberOfNestedStateMachines());

    StateMachine nested = parent.getNestedStateMachine(0);
    State state1a = nested.getState(0);
    State state1b = nested.getState(1);

    Assert.assertEquals(1, state1a.numberOfReqImplementations());
    Assert.assertEquals(0, state1b.numberOfReqImplementations());
  }

  //Issue 2377
  @Test
  public void ReqUserStoryBasic()
  {
    assertNoWarningsParse("452_ReqUserStoryBasic.ump");
  }
  //Issue 2377 (User Story)
  @Test
  public void ReqNormalStillWorksAfterUserStoryGrammar()
  {
    assertNoWarningsParse("452_ReqNormalStillWorks.ump");
  }
  //Issue 2377 (User Story)
  @Test
  public void ReqUserStoryStructuredAll()
  {
    assertNoWarningsParse("453_ReqUserStoryStructuredAll.ump");

    Requirement req = model.getAllRequirements().get("US2");
    Assert.assertNotNull(req);
    Assert.assertEquals("userStory", req.getLanguage());
    Assert.assertEquals("", req.getStatement());
    Assert.assertEquals("customer", req.getWho());
    Assert.assertEquals("password is forgotten", req.getWhen());
    Assert.assertEquals("reset my password", req.getWhat());
    Assert.assertEquals("regain access to my account", req.getWhy());
  }
  //Issue 2377 (User Story)
  @Test
  public void ReqUserStoryStructuredPartial()
  {
    assertNoWarningsParse("453_ReqUserStoryStructuredPartial.ump");

    Requirement req = model.getAllRequirements().get("US3");
    Assert.assertNotNull(req);
    Assert.assertEquals("userStory", req.getLanguage());
    Assert.assertEquals("", req.getStatement());
    Assert.assertEquals("administrator", req.getWho());
    Assert.assertNull(req.getWhen());
    Assert.assertEquals("manage users", req.getWhat());
    Assert.assertNull(req.getWhy());
  }
  //Issue 2377 (User Story)
  @Test
  public void ReqUserstoryAliasLowercase()
  {
    assertNoWarningsParse("454_ReqUserstoryAlias.ump");

    Requirement req = model.getAllRequirements().get("US5");
    Assert.assertNotNull(req);
    Assert.assertEquals("userStory", req.getLanguage());
    Assert.assertEquals("customer", req.getWho());
    Assert.assertEquals("reset password", req.getWhat());
  }
  //Issue 2377 (User Story)
  @Test
  public void ReqUserstoryAliasCamelCase()
  {
    assertNoWarningsParse("454_ReqUserStoryCamelCase.ump");

    Requirement req = model.getAllRequirements().get("US6");
    Assert.assertNotNull(req);
    Assert.assertEquals("userStory", req.getLanguage());
    Assert.assertEquals("customer", req.getWho());
    Assert.assertEquals("reset password", req.getWhat());
  }
  //Issue 2378 (Use Case)
  @Test
  public void ReqUseCaseBasic()
  {
    assertNoWarningsParse("454_ReqUseCaseBasic.ump");
  }
  //Issue 2378 (Use Case)
  @Test
  public void ReqUsecaseAliasLowercase()
  {
    assertNoWarningsParse("454_ReqUsecaseAlias.ump");
  }
  //Issue 2378 (Use Case)
  @Test
  public void ReqNormalStillWorksAfterUseCaseGrammar()
  {
    assertNoWarningsParse("454_ReqNormalStillWorksAfterUseCase.ump");
  }
  //Issue 2378 (Use Case)
  @Test
  public void ReqUseCaseStructuredAll()
  {
    assertNoWarningsParse("455_ReqUseCaseStructuredAll.ump");
  }
  //Issue 2378 (Use Case)
  @Test
  public void ReqUseCaseStructuredPartial()
  {
    assertNoWarningsParse("455_ReqUseCaseStructuredPartial.ump");
  }
  //Issue 2378 (Use Case)
  @Test
  public void ReqUseCaseMultipleSteps()
  {
    assertNoWarningsParse("455_ReqUseCaseMultipleSteps.ump");
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityBasic()
  {
    assertHasWarningsParse("456_ReqQualityBasic.ump", 406);

    Requirement req = model.getAllRequirements().get("Speed");
    Assert.assertNotNull(req);
    Assert.assertEquals("INVALID", req.getLanguage());
    Assert.assertEquals(3, req.numberOfQualityClasses());
    Assert.assertEquals("High", req.getQualityClass(0).getName());
    Assert.assertEquals("Medium", req.getQualityClass(1).getName());
    Assert.assertEquals("Low", req.getQualityClass(2).getName());
    Assert.assertEquals("", req.getQualityClass(0).getContent());
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityAliases()
  {
    assertHasWarningsParse("456_ReqQualityAliases.ump", 406);

    Requirement req1 = model.getAllRequirements().get("Q1");
    Assert.assertNotNull(req1);
    Assert.assertEquals("INVALID", req1.getLanguage());
    Assert.assertEquals(2, req1.numberOfQualityClasses());

    Requirement req2 = model.getAllRequirements().get("Q2");
    Assert.assertNotNull(req2);
    Assert.assertEquals("INVALID", req2.getLanguage());
    Assert.assertEquals(2, req2.numberOfQualityClasses());
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityCoexistence()
  {
    assertNoWarningsParse("456_ReqQualityCoexistence.ump");

    Requirement req = model.getAllRequirements().get("Speed");
    Assert.assertNotNull(req);
    Assert.assertEquals("userStory", req.getLanguage());
    Assert.assertEquals("architect", req.getWho());
    Assert.assertEquals("compare designs", req.getWhat());
    Assert.assertEquals(3, req.numberOfQualityClasses());
    Assert.assertEquals("High", req.getQualityClass(0).getName());
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityNonEmptyWarning()
  {
    assertHasWarningsParse("456_ReqQualityNonEmptyWarning.ump", 403);
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqNormalStillWorksAfterQuality()
  {
    assertNoWarningsParse("456_ReqNormalStillWorksAfterQuality.ump");
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityWithSemicolons()
  {
    assertFailedParse("456_ReqQualityWithSemicolons.ump", 1500);

    Requirement req = model.getAllRequirements().get("Speed");
    Assert.assertNotNull(req);
    Assert.assertEquals(3, req.numberOfQualityClasses());
    Assert.assertEquals("High", req.getQualityClass(0).getName());
    Assert.assertEquals("Medium", req.getQualityClass(1).getName());
    Assert.assertEquals("Low", req.getQualityClass(2).getName());
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityAccumulate()
  {
    assertHasWarningsParse("456_ReqQualityAccumulate.ump", 406);

    Requirement req = model.getAllRequirements().get("Speed");
    Assert.assertNotNull(req);
    Assert.assertEquals("INVALID", req.getLanguage());
    Assert.assertEquals(3, req.numberOfQualityClasses());
    Assert.assertEquals("High", req.getQualityClass(0).getName());
    Assert.assertEquals("Medium", req.getQualityClass(1).getName());
    Assert.assertEquals("Low", req.getQualityClass(2).getName());
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityThenPlain()
  {
    assertHasWarningsParse("456_ReqQualityThenPlain.ump", 406);

    Requirement req = model.getAllRequirements().get("R1");
    Assert.assertNotNull(req);
    Assert.assertEquals("", req.getLanguage());
    Assert.assertEquals(1, req.numberOfQualityClasses());
    Assert.assertEquals("High", req.getQualityClass(0).getName());
    Assert.assertEquals("Some plain text requirement.", req.getStatement().trim());
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityThenUserStory()
  {
    assertHasWarningsParse("456_ReqQualityThenUserStory.ump", 406);

    Requirement req = model.getAllRequirements().get("Speed");
    Assert.assertNotNull(req);
    Assert.assertEquals("userStory", req.getLanguage());
    Assert.assertEquals("architect", req.getWho());
    Assert.assertEquals("compare designs", req.getWhat());
    Assert.assertEquals(2, req.numberOfQualityClasses());
    Assert.assertEquals("High", req.getQualityClass(0).getName());
    Assert.assertEquals("Low", req.getQualityClass(1).getName());
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualitySingleClass()
  {
    assertNoWarningsParse("456_ReqQualitySingleClass.ump");

    Requirement req = model.getAllRequirements().get("R1");
    Assert.assertNotNull(req);
    Assert.assertEquals("", req.getLanguage());
    Assert.assertEquals(1, req.numberOfQualityClasses());
    Assert.assertEquals("OnlyOne", req.getQualityClass(0).getName());
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityManyClasses()
  {
    assertNoWarningsParse("456_ReqQualityManyClasses.ump");

    Requirement req = model.getAllRequirements().get("R1");
    Assert.assertNotNull(req);
    Assert.assertEquals("", req.getLanguage());
    Assert.assertEquals(12, req.numberOfQualityClasses());
    Assert.assertEquals("A", req.getQualityClass(0).getName());
    Assert.assertEquals("B", req.getQualityClass(1).getName());
    Assert.assertEquals("C", req.getQualityClass(2).getName());
    Assert.assertEquals("D", req.getQualityClass(3).getName());
    Assert.assertEquals("E", req.getQualityClass(4).getName());
    Assert.assertEquals("F", req.getQualityClass(5).getName());
    Assert.assertEquals("G", req.getQualityClass(6).getName());
    Assert.assertEquals("H", req.getQualityClass(7).getName());
    Assert.assertEquals("I", req.getQualityClass(8).getName());
    Assert.assertEquals("J", req.getQualityClass(9).getName());
    Assert.assertEquals("K", req.getQualityClass(10).getName());
    Assert.assertEquals("L", req.getQualityClass(11).getName());
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualitySingleLineDense()
  {
    assertNoWarningsParse("456_ReqQualitySingleLineDense.ump");

    Requirement req = model.getAllRequirements().get("R1");
    Assert.assertNotNull(req);
    Assert.assertEquals("", req.getLanguage());
    Assert.assertEquals(3, req.numberOfQualityClasses());
    Assert.assertEquals("X", req.getQualityClass(0).getName());
    Assert.assertEquals("Y", req.getQualityClass(1).getName());
    Assert.assertEquals("Z", req.getQualityClass(2).getName());
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityUnderscorePrefix()
  {
    assertNoWarningsParse("456_ReqQualityUnderscorePrefix.ump");

    Requirement req = model.getAllRequirements().get("R1");
    Assert.assertNotNull(req);
    Assert.assertEquals("", req.getLanguage());
    Assert.assertEquals(2, req.numberOfQualityClasses());
    Assert.assertEquals("_Internal", req.getQualityClass(0).getName());
    Assert.assertEquals("_Secure", req.getQualityClass(1).getName());
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityDigitsInName()
  {
    assertNoWarningsParse("456_ReqQualityDigitsInName.ump");

    Requirement req = model.getAllRequirements().get("R1");
    Assert.assertNotNull(req);
    Assert.assertEquals("", req.getLanguage());
    Assert.assertEquals(2, req.numberOfQualityClasses());
    Assert.assertEquals("Level1", req.getQualityClass(0).getName());
    Assert.assertEquals("Class99", req.getQualityClass(1).getName());
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualitySingleCharName()
  {
    assertNoWarningsParse("456_ReqQualitySingleCharName.ump");

    Requirement req = model.getAllRequirements().get("R1");
    Assert.assertNotNull(req);
    Assert.assertEquals("", req.getLanguage());
    Assert.assertEquals(3, req.numberOfQualityClasses());
    Assert.assertEquals("A", req.getQualityClass(0).getName());
    Assert.assertEquals("B", req.getQualityClass(1).getName());
    Assert.assertEquals("C", req.getQualityClass(2).getName());
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityExtraWhitespace()
  {
    assertNoWarningsParse("456_ReqQualityExtraWhitespace.ump");

    Requirement req = model.getAllRequirements().get("R1");
    Assert.assertNotNull(req);
    Assert.assertEquals("", req.getLanguage());
    Assert.assertEquals(3, req.numberOfQualityClasses());
    Assert.assertEquals("High", req.getQualityClass(0).getName());
    Assert.assertEquals("Medium", req.getQualityClass(1).getName());
    Assert.assertEquals("Low", req.getQualityClass(2).getName());
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityWithUseCase()
  {
    assertNoWarningsParse("456_ReqQualityWithUseCase.ump");

    Requirement req = model.getAllRequirements().get("UC1");
    Assert.assertNotNull(req);
    Assert.assertEquals("useCase", req.getLanguage());
    Assert.assertEquals(2, req.numberOfQualityClasses());
    Assert.assertEquals("High", req.getQualityClass(0).getName());
    Assert.assertEquals("Low", req.getQualityClass(1).getName());
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityMultipleReqIDs()
  {
    assertNoWarningsParse("456_ReqQualityMultipleReqIDs.ump");

    Requirement speedReq = model.getAllRequirements().get("Speed");
    Assert.assertNotNull(speedReq);
    Assert.assertEquals("", speedReq.getLanguage());
    Assert.assertEquals(2, speedReq.numberOfQualityClasses());
    Assert.assertEquals("High", speedReq.getQualityClass(0).getName());
    Assert.assertEquals("Low", speedReq.getQualityClass(1).getName());

    Requirement safetyReq = model.getAllRequirements().get("Safety");
    Assert.assertNotNull(safetyReq);
    Assert.assertEquals("", safetyReq.getLanguage());
    Assert.assertEquals(2, safetyReq.numberOfQualityClasses());
    Assert.assertEquals("Critical", safetyReq.getQualityClass(0).getName());
    Assert.assertEquals("Normal", safetyReq.getQualityClass(1).getName());
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityAccumulateThree()
  {
    assertNoWarningsParse("456_ReqQualityAccumulateThree.ump");

    Requirement req = model.getAllRequirements().get("R1");
    Assert.assertNotNull(req);
    Assert.assertEquals("", req.getLanguage());
    Assert.assertEquals(3, req.numberOfQualityClasses());
    Assert.assertEquals("Alpha", req.getQualityClass(0).getName());
    Assert.assertEquals("Beta", req.getQualityClass(1).getName());
    Assert.assertEquals("Gamma", req.getQualityClass(2).getName());
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityKeywordLikeNames()
  {
    assertNoWarningsParse("456_ReqQualityKeywordLikeNames.ump");

    Requirement req = model.getAllRequirements().get("R1");
    Assert.assertNotNull(req);
    Assert.assertEquals("", req.getLanguage());
    Assert.assertEquals(3, req.numberOfQualityClasses());
    Assert.assertEquals("QualityAttr", req.getQualityClass(0).getName());
    Assert.assertEquals("ReqLevel", req.getQualityClass(1).getName());
    Assert.assertEquals("ClassType", req.getQualityClass(2).getName());
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityWhitespaceOnlyBraces()
  {
    assertNoWarningsParse("456_ReqQualityWhitespaceOnlyBraces.ump");

    Requirement req = model.getAllRequirements().get("R1");
    Assert.assertNotNull(req);
    Assert.assertEquals(1, req.numberOfQualityClasses());
    Assert.assertEquals("High", req.getQualityClass(0).getName());
    Assert.assertEquals("", req.getQualityClass(0).getContent());
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityLongClassName()
  {
    assertNoWarningsParse("456_ReqQualityLongClassName.ump");

    Requirement req = model.getAllRequirements().get("R1");
    Assert.assertNotNull(req);
    Assert.assertEquals("", req.getLanguage());
    Assert.assertEquals(1, req.numberOfQualityClasses());
    Assert.assertEquals("AVeryLongQualityClassNameThatDefinitelyExceedsOneHundredCharactersInTotalLengthForTestingPurposesOnly", req.getQualityClass(0).getName());
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityUseCaseReversed()
  {
    assertHasWarningsParse("456_ReqQualityUseCaseReversed.ump", 406);

    Requirement req = model.getAllRequirements().get("Speed");
    Assert.assertNotNull(req);
    Assert.assertEquals("useCase", req.getLanguage());
    Assert.assertEquals(2, req.numberOfQualityClasses());
    Assert.assertEquals("High", req.getQualityClass(0).getName());
    Assert.assertEquals("Low", req.getQualityClass(1).getName());
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityEmptySection405()
  {
    assertHasWarningsParse("456_ReqQualityEmptySection405.ump", 405);
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityEmptySectionWhitespace405()
  {
    assertHasWarningsParse("456_ReqQualityEmptySectionWhitespace405.ump", 405);
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityMissingBraces407()
  {
    assertFailedParse("456_ReqQualityMissingBraces407.ump", 407);
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityMultipleBareIds407()
  {
    assertFailedParse("456_ReqQualityMultipleBareIds407.ump", 407);
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityMixedValidAndBare407()
  {
    assertFailedParse("456_ReqQualityMixedValidAndBare407.ump", 407);

    Requirement req = model.getAllRequirements().get("R1");
    Assert.assertNotNull(req);
    Assert.assertEquals(1, req.numberOfQualityClasses());
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityOrphanBraces1504()
  {
    assertFailedParse("456_ReqQualityOrphanBraces1504.ump", 1504);
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualitySpecialChars1500()
  {
    assertFailedParse("456_ReqQualitySpecialChars1500.ump", 1500);
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityMultipleNonEmpty403()
  {
    assertHasWarningsParse("456_ReqQualityMultipleNonEmpty403.ump", 403, 0);
    Assert.assertEquals(403, parser.getParseResult().getErrorMessage(1).getErrorType().getErrorCode());

    Requirement req = model.getAllRequirements().get("R1");
    Assert.assertNotNull(req);
    Assert.assertEquals(3, req.numberOfQualityClasses());
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityMixedValidAndWarned403()
  {
    assertHasWarningsParse("456_ReqQualityMixedValidAndWarned403.ump", 403);

    Requirement req = model.getAllRequirements().get("R1");
    Assert.assertNotNull(req);
    Assert.assertEquals(3, req.numberOfQualityClasses());
    Assert.assertEquals("content", req.getQualityClass(1).getContent());
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityStandalone406()
  {
    assertHasWarningsParse("456_ReqQualityStandalone406.ump", 406);

    Requirement req = model.getAllRequirements().get("Standalone");
    Assert.assertNotNull(req);
    Assert.assertEquals(2, req.numberOfQualityClasses());
    Assert.assertEquals("INVALID", req.getLanguage());
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityLanguageConflict402()
  {
    assertHasWarningsParse("456_ReqQualityLanguageConflict402.ump", 402);
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityGrammarBraceMismatch()
  {
    assertBraceMismatchError("456_ReqQualityGrammarBraceMismatch.ump", 1502);
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityWithImplementsReq()
  {
    assertNoWarningsParse("456_ReqQualityWithImplementsReq.ump");

    Requirement req = model.getAllRequirements().get("R1");
    Assert.assertNotNull(req);
    Assert.assertEquals("userStory", req.getLanguage());
    Assert.assertEquals(2, req.numberOfQualityClasses());
    Assert.assertEquals("Performance", req.getQualityClass(0).getName());
    Assert.assertEquals("Security", req.getQualityClass(1).getName());

    UmpleClass itemClass = model.getUmpleClass("Item");
    Assert.assertNotNull(itemClass);
    Assert.assertEquals(2, itemClass.numberOfAttributes());
    Assert.assertEquals(1, itemClass.numberOfReqImplementations());
    Assert.assertEquals("R1", itemClass.getReqImplementation(0).getIdentifier());
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityInsideTrait()
  {
    assertNoWarningsParse("456_ReqQualityInsideTrait.ump");

    Requirement req = model.getAllRequirements().get("R1");
    Assert.assertNotNull(req);
    Assert.assertEquals("userStory", req.getLanguage());
    Assert.assertEquals(1, req.numberOfQualityClasses());
    Assert.assertEquals("Reliability", req.getQualityClass(0).getName());

    UmpleTrait loggable = model.getUmpleTrait("Loggable");
    Assert.assertNotNull(loggable);
    Assert.assertEquals(1, loggable.numberOfAttributes());
    Assert.assertEquals(1, loggable.numberOfReqImplementations());
    Assert.assertEquals("R1", loggable.getReqImplementation(0).getIdentifier());
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityMixedReqTypes()
  {
    assertNoWarningsParse("456_ReqQualityMixedReqTypes.ump");

    Requirement r1 = model.getAllRequirements().get("R1");
    Assert.assertNotNull(r1);
    Assert.assertEquals("", r1.getLanguage());
    Assert.assertEquals(0, r1.numberOfQualityClasses());
    Assert.assertEquals("Simple plain requirement.", r1.getStatement().trim());

    Requirement r2 = model.getAllRequirements().get("R2");
    Assert.assertNotNull(r2);
    Assert.assertEquals("userStory", r2.getLanguage());
    Assert.assertEquals(2, r2.numberOfQualityClasses());
    Assert.assertEquals("Accuracy", r2.getQualityClass(0).getName());
    Assert.assertEquals("Coverage", r2.getQualityClass(1).getName());
    Assert.assertEquals("tester", r2.getWho());
    Assert.assertEquals("validate", r2.getWhat());

    Requirement r3 = model.getAllRequirements().get("R3");
    Assert.assertNotNull(r3);
    Assert.assertEquals("useCase", r3.getLanguage());
    Assert.assertEquals(1, r3.numberOfQualityClasses());
    Assert.assertEquals("Usability", r3.getQualityClass(0).getName());
  }
  //Issue 2144 (Quality)
  @Test
  public void ReqQualityWithClassAndAssociations()
  {
    assertNoWarningsParse("456_ReqQualityWithClassAndAssociations.ump");

    Requirement req = model.getAllRequirements().get("R1");
    Assert.assertNotNull(req);
    Assert.assertEquals(2, req.numberOfQualityClasses());
    Assert.assertEquals("Scalability", req.getQualityClass(0).getName());
    Assert.assertEquals("Maintainability", req.getQualityClass(1).getName());

    UmpleClass customerClass = model.getUmpleClass("Customer");
    Assert.assertNotNull(customerClass);
    Assert.assertEquals(2, customerClass.numberOfAttributes());
    Assert.assertEquals(1, customerClass.numberOfReqImplementations());
    Assert.assertEquals("R1", customerClass.getReqImplementation(0).getIdentifier());

    UmpleClass orderClass = model.getUmpleClass("Order");
    Assert.assertNotNull(orderClass);
    Assert.assertEquals(1, orderClass.numberOfAttributes());
    Assert.assertEquals(1, orderClass.numberOfReqImplementations());
    Assert.assertEquals("R1", orderClass.getReqImplementation(0).getIdentifier());

    List<Association> associations = model.getAssociations();
    Assert.assertEquals(1, associations.size());
  }

  //Issue 2144 (Quality - implementsReq with quality class parameter)
  @Test
  public void ReqQualityImplReqBasic()
  {
    assertNoWarningsParse("456_ReqQualityImplReqBasic.ump");

    Requirement req = model.getAllRequirements().get("Speed");
    Assert.assertNotNull(req);
    Assert.assertEquals(2, req.numberOfQualityClasses());

    // Check that the ReqImplementation has qualityClassName set
    List<ReqImplementation> impls = model.getReqImplementations();
    Assert.assertTrue(impls.size() >= 1);
    ReqImplementation speedImpl = null;
    for (ReqImplementation ri : impls) {
      if ("Speed".equals(ri.getIdentifier())) { speedImpl = ri; break; }
    }
    Assert.assertNotNull(speedImpl);
    Assert.assertEquals("High", speedImpl.getQualityClassName());
    Assert.assertNotNull(speedImpl.getQualityClass());
    Assert.assertEquals("High", speedImpl.getQualityClass().getName());
  }

  //Issue 2144 (Quality - mixed bare and quality class refs)
  @Test
  public void ReqQualityImplReqMixed()
  {
    assertNoWarningsParse("456_ReqQualityImplReqMixed.ump");

    List<ReqImplementation> impls = model.getReqImplementations();
    Assert.assertTrue(impls.size() >= 2);

    ReqImplementation r1Impl = null;
    ReqImplementation speedImpl = null;
    for (ReqImplementation ri : impls) {
      if ("R1".equals(ri.getIdentifier())) r1Impl = ri;
      if ("Speed".equals(ri.getIdentifier())) speedImpl = ri;
    }
    Assert.assertNotNull(r1Impl);
    Assert.assertNull(r1Impl.getQualityClassName());

    Assert.assertNotNull(speedImpl);
    Assert.assertEquals("High", speedImpl.getQualityClassName());
    Assert.assertNotNull(speedImpl.getQualityClass());
  }

  //Issue 2144 (Quality - multiple quality class parameters)
  @Test
  public void ReqQualityImplReqMultiQuality()
  {
    assertNoWarningsParse("456_ReqQualityImplReqMultiQuality.ump");

    ReqImplementation speedImpl = null;
    ReqImplementation securityImpl = null;
    for (ReqImplementation ri : model.getReqImplementations()) {
      if ("Speed".equals(ri.getIdentifier())) speedImpl = ri;
      if ("Security".equals(ri.getIdentifier())) securityImpl = ri;
    }
    Assert.assertNotNull(speedImpl);
    Assert.assertEquals("High", speedImpl.getQualityClassName());
    Assert.assertNotNull(speedImpl.getQualityClass());

    Assert.assertNotNull(securityImpl);
    Assert.assertEquals("Perfect", securityImpl.getQualityClassName());
    Assert.assertNotNull(securityImpl.getQualityClass());
  }

  //Issue 2144 (Quality - backward compatibility)
  @Test
  public void ReqQualityImplReqBackwardCompat()
  {
    assertNoWarningsParse("456_ReqQualityImplReqBackwardCompat.ump");

    List<ReqImplementation> impls = model.getReqImplementations();
    Assert.assertEquals(1, impls.size());
    Assert.assertEquals("R1", impls.get(0).getIdentifier());
    Assert.assertNull(impls.get(0).getQualityClassName());
  }

  //Issue 2144 (Quality - error 408: no quality classes defined)
  @Test
  public void ReqQualityImplReqWarning408()
  {
    boolean answer = parseWarnings("456_ReqQualityImplReqWarning408.ump");
    Assert.assertEquals(false, answer);
    Assert.assertEquals(408, parser.getParseResult().getErrorMessage(0).getErrorType().getErrorCode());
  }

  //Issue 2144 (Quality - error 409: quality class not found)
  @Test
  public void ReqQualityImplReqWarning409()
  {
    boolean answer = parseWarnings("456_ReqQualityImplReqWarning409.ump");
    Assert.assertEquals(false, answer);
    Assert.assertEquals(409, parser.getParseResult().getErrorMessage(0).getErrorType().getErrorCode());
  }

  //Issue 2144 (Quality - warning 401 only when req not found, no cascading 408/409)
  @Test
  public void ReqQualityImplReqWarning401WithQuality()
  {
    assertHasWarningsParse("456_ReqQualityImplReqWarning401WithQuality.ump", 401);
    // Only warning 401 should fire, no cascading 408/409
    Assert.assertEquals(1, parser.getParseResult().numberOfErrorMessages());
  }

  //Issue 2144 (Quality - multi-identifier fix)
  @Test
  public void ReqQualityImplReqMultiIdentifier()
  {
    assertNoWarningsParse("456_ReqQualityImplReqMultiIdentifier.ump");

    List<ReqImplementation> impls = model.getReqImplementations();
    Assert.assertEquals(3, impls.size());

    java.util.Set<String> ids = new java.util.HashSet<>();
    for (ReqImplementation ri : impls) ids.add(ri.getIdentifier());
    Assert.assertTrue(ids.contains("R1"));
    Assert.assertTrue(ids.contains("R2"));
    Assert.assertTrue(ids.contains("R3"));

    UmpleClass itemClass = model.getUmpleClass("Item");
    Assert.assertNotNull(itemClass);
    Assert.assertEquals(3, itemClass.numberOfReqImplementations());

    ids.clear();
    for (ReqImplementation ri : itemClass.getReqImplementations()) ids.add(ri.getIdentifier());
    Assert.assertTrue(ids.contains("R1"));
    Assert.assertTrue(ids.contains("R2"));
    Assert.assertTrue(ids.contains("R3"));
  }

  @Test
  public void ReqImplMixsetSeparateStatements()
  {
    assertNoWarningsParse("456_ReqImplMixsetSeparateStatements.ump");

    Mixset designA = model.getMixset("DesignA");
    Assert.assertNotNull(designA);
    Assert.assertEquals(2, designA.numberOfReqImplementations());

    Set<String> ids = new HashSet<String>();
    for (ReqImplementation ri : designA.getReqImplementations()) ids.add(ri.getIdentifier());
    Assert.assertTrue(ids.contains("R1"));
    Assert.assertTrue(ids.contains("R2"));
  }

  @Test
  public void ReqImplMixsetNoLeakage()
  {
    assertNoWarningsParse("456_ReqImplMixsetNoLeakage.ump");

    Mixset designA = model.getMixset("DesignA");
    Mixset designB = model.getMixset("DesignB");
    Assert.assertNotNull(designA);
    Assert.assertNotNull(designB);
    Assert.assertEquals(1, designA.numberOfReqImplementations());
    Assert.assertEquals("R1", designA.getReqImplementation(0).getIdentifier());
    Assert.assertEquals(0, designB.numberOfReqImplementations());
  }

  @Test
  public void ReqImplTopLevelAssociationMultiIdentifier()
  {
    assertNoWarningsParse("456_ReqImplTopLevelAssociationMultiIdentifier.ump");

    List<Association> associations = model.getAssociations();
    Assert.assertEquals(1, associations.size());
    Assert.assertEquals(2, associations.get(0).numberOfReqImplementations());

    Set<String> ids = new HashSet<String>();
    for (ReqImplementation ri : associations.get(0).getReqImplementations()) ids.add(ri.getIdentifier());
    Assert.assertTrue(ids.contains("R1"));
    Assert.assertTrue(ids.contains("R2"));
  }

  @Test
  public void ReqImplAssociationBlockMultiIdentifier()
  {
    assertNoWarningsParse("456_ReqImplAssociationBlockMultiIdentifier.ump");

    List<Association> associations = model.getAssociations();
    Assert.assertEquals(2, associations.size());
    Assert.assertEquals(2, associations.get(0).numberOfReqImplementations());
    Assert.assertEquals(0, associations.get(1).numberOfReqImplementations());

    Set<String> ids = new HashSet<String>();
    for (ReqImplementation ri : associations.get(0).getReqImplementations()) ids.add(ri.getIdentifier());
    Assert.assertTrue(ids.contains("R1"));
    Assert.assertTrue(ids.contains("R2"));
  }

  @Test
  public void ReqImplStateMachineMultiIdentifier()
  {
    assertNoWarningsParse("456_ReqImplStateMachineMultiIdentifier.ump");

    Assert.assertEquals(4, model.getReqImplementations().size());

    StateMachine sm = model.getUmpleClass("X").getStateMachine(0);
    State state1 = sm.getState(0);
    State state2 = sm.getState(1);

    Assert.assertEquals(2, sm.numberOfReqImplementations());
    Assert.assertEquals(2, state1.numberOfReqImplementations());
    Assert.assertEquals(0, state2.numberOfReqImplementations());

    Set<String> ids = new HashSet<String>();
    for (ReqImplementation ri : sm.getReqImplementations()) ids.add(ri.getIdentifier());
    Assert.assertTrue(ids.contains("R1"));
    Assert.assertTrue(ids.contains("R2"));

    ids.clear();
    for (ReqImplementation ri : state1.getReqImplementations()) ids.add(ri.getIdentifier());
    Assert.assertTrue(ids.contains("R3"));
    Assert.assertTrue(ids.contains("R4"));
  }

  @Test
  public void ReqImplTraitMultiIdentifierWithQuality()
  {
    assertNoWarningsParse("456_ReqImplTraitMultiIdentifierWithQuality.ump");

    UmpleTrait loggable = model.getUmpleTrait("Loggable");
    Assert.assertNotNull(loggable);
    Assert.assertEquals(2, loggable.numberOfReqImplementations());

    ReqImplementation loggingImpl = null;
    ReqImplementation auditImpl = null;
    for (ReqImplementation ri : loggable.getReqImplementations()) {
      if ("Logging".equals(ri.getIdentifier())) loggingImpl = ri;
      if ("Audit".equals(ri.getIdentifier())) auditImpl = ri;
    }

    Assert.assertNotNull(loggingImpl);
    Assert.assertEquals("Reliability", loggingImpl.getQualityClassName());
    Assert.assertNotNull(loggingImpl.getQualityClass());
    Assert.assertEquals("Reliability", loggingImpl.getQualityClass().getName());

    Assert.assertNotNull(auditImpl);
    Assert.assertEquals("Security", auditImpl.getQualityClassName());
    Assert.assertNotNull(auditImpl.getQualityClass());
    Assert.assertEquals("Security", auditImpl.getQualityClass().getName());
  }

  @Test
  public void ReqImplActiveMethodMultiIdentifier()
  {
    assertNoWarningsParse("456_ReqImplActiveMethodMultiIdentifier.ump");

    UmpleClass worker = model.getUmpleClass("Worker");
    Assert.assertNotNull(worker);
    Assert.assertEquals(1, worker.numberOfActiveMethods());

    ActiveMethod method = worker.getActiveMethod(0);
    Assert.assertNotNull(method);

    List<ActiveDirectionHandlerBody> requirementBodies = new ArrayList<ActiveDirectionHandlerBody>();
    for (ActiveDirectionHandlerBody body : method.getMethodBody().getActiveDirectionHandlerBodies()) {
      if (body.getBodyType() == ActiveDirectionHandlerBody.BodyType.REQUIREMENT) {
        requirementBodies.add(body);
      }
    }

    Assert.assertEquals(2, requirementBodies.size());

    Set<String> ids = new HashSet<String>();
    for (ActiveDirectionHandlerBody body : requirementBodies) {
      Assert.assertNotNull(body.getRequirement());
      ids.add(body.getRequirement().getIdentifier());
    }
    Assert.assertTrue(ids.contains("R1"));
    Assert.assertTrue(ids.contains("R2"));
  }

  //Issue 2378 (Use Case Parsing)
  @Test
  public void ReqUsecaseAliasLowercaseParsed()
  {
    assertNoWarningsParse("454_ReqUsecaseAlias.ump");
    Requirement req = model.getAllRequirements().get("UC1A");
    Assert.assertNotNull(req);
    Assert.assertEquals("useCase", req.getLanguage());
  }

  //Issue 2378 (Use Case Parsing)
  @Test
  public void ReqUseCaseStructuredAllParsed()
  {
    assertNoWarningsParse("455_ReqUseCaseStructuredAll.ump");
    Requirement req = model.getAllRequirements().get("UC2");
    Assert.assertNotNull(req);
    Assert.assertEquals("useCase", req.getLanguage());
    Assert.assertEquals("", req.getStatement());

    Assert.assertEquals("customer", req.getWho());
    Assert.assertEquals("cart is ready", req.getWhen());
    Assert.assertEquals("complete checkout", req.getWhat());
    Assert.assertEquals("purchase selected items", req.getWhy());

    Assert.assertEquals(2, req.numberOfUseCaseSteps());

    Assert.assertEquals("1", req.getUseCaseStep(0).getId());
    Assert.assertEquals(UseCaseStep.UseCaseStepType.UserStep, req.getUseCaseStep(0).getStepType());
    Assert.assertEquals("confirm order", req.getUseCaseStep(0).getContent());

    Assert.assertEquals("1", req.getUseCaseStep(1).getId());
    Assert.assertEquals(UseCaseStep.UseCaseStepType.SystemResponse, req.getUseCaseStep(1).getStepType());
    Assert.assertEquals("display total price", req.getUseCaseStep(1).getContent());
  }

  //Issue 2378 (Use Case Parsing)
  @Test
  public void ReqUseCaseMultipleStepsParsed()
  {
    assertNoWarningsParse("455_ReqUseCaseMultipleSteps.ump");
    Requirement req = model.getAllRequirements().get("UC4");
    Assert.assertNotNull(req);
    Assert.assertEquals("useCase", req.getLanguage());

    Assert.assertEquals(4, req.numberOfUseCaseSteps());

    Assert.assertEquals("1", req.getUseCaseStep(0).getId());
    Assert.assertEquals(UseCaseStep.UseCaseStepType.UserStep, req.getUseCaseStep(0).getStepType());
    Assert.assertEquals("select product", req.getUseCaseStep(0).getContent());

    Assert.assertEquals("1", req.getUseCaseStep(1).getId());
    Assert.assertEquals(UseCaseStep.UseCaseStepType.SystemResponse, req.getUseCaseStep(1).getStepType());
    Assert.assertEquals("display price", req.getUseCaseStep(1).getContent());

    Assert.assertEquals("2", req.getUseCaseStep(2).getId());
    Assert.assertEquals(UseCaseStep.UseCaseStepType.UserStep, req.getUseCaseStep(2).getStepType());
    Assert.assertEquals("enter quantity", req.getUseCaseStep(2).getContent());

    Assert.assertEquals("2", req.getUseCaseStep(3).getId());
    Assert.assertEquals(UseCaseStep.UseCaseStepType.SystemResponse, req.getUseCaseStep(3).getStepType());
    Assert.assertEquals("update total", req.getUseCaseStep(3).getContent());
  }

  //Issue 2378 (Extended Use Case syntax)
  @Test
  public void ReqUseCaseInclude()
  {
    assertNoWarningsParse("457_ReqUseCaseInclude.ump");
    Requirement req = model.getAllRequirements().get("UC7");
    Assert.assertNotNull(req);
    Assert.assertEquals("useCase", req.getLanguage());
    Assert.assertEquals("", req.getStatement());
    Assert.assertEquals("customer", req.getWho());

    Assert.assertEquals(2, req.numberOfIncludedUseCases());
    Assert.assertEquals("UC1", req.getIncludedUseCase(0));
    Assert.assertEquals("UC2", req.getIncludedUseCase(1));
    Assert.assertEquals(0, req.numberOfParentUseCases());

    Assert.assertEquals(1, req.numberOfUseCaseSteps());
    Assert.assertEquals("start checkout", req.getUseCaseStep(0).getContent());
  }

  //Issue 2378 (Extended Use Case syntax)
  @Test
  public void ReqUseCaseIsA()
  {
    assertNoWarningsParse("457_ReqUseCaseIsA.ump");
    Requirement req = model.getAllRequirements().get("UC8");
    Assert.assertNotNull(req);
    Assert.assertEquals("useCase", req.getLanguage());
    Assert.assertEquals("", req.getStatement());

    Assert.assertEquals(1, req.numberOfParentUseCases());
    Assert.assertEquals("UC1", req.getParentUseCase(0));
    Assert.assertEquals(0, req.numberOfIncludedUseCases());

    Assert.assertEquals(1, req.numberOfUseCaseSteps());
    Assert.assertEquals("pay with the saved card", req.getUseCaseStep(0).getContent());
  }

  //Issue 2378 (Extended Use Case syntax)
  @Test
  public void ReqUseCaseIsAMultipleParents()
  {
    assertNoWarningsParse("457_ReqUseCaseIsAMultipleParents.ump");
    Requirement req = model.getAllRequirements().get("UC11");
    Assert.assertNotNull(req);
    Assert.assertEquals("useCase", req.getLanguage());
    Assert.assertEquals("", req.getStatement());

    Assert.assertEquals(2, req.numberOfParentUseCases());
    Assert.assertEquals("UC1", req.getParentUseCase(0));
    Assert.assertEquals("UC2", req.getParentUseCase(1));
    Assert.assertEquals(0, req.numberOfIncludedUseCases());

    Assert.assertEquals(1, req.numberOfUseCaseSteps());
    Assert.assertEquals("confirm the order", req.getUseCaseStep(0).getContent());
  }

  //Issue 2378 (Extended Use Case syntax)
  @Test
  public void ReqUseCaseStepConditions()
  {
    assertNoWarningsParse("457_ReqUseCaseStepConditions.ump");
    Requirement req = model.getAllRequirements().get("UC9");
    Assert.assertNotNull(req);
    Assert.assertEquals("useCase", req.getLanguage());

    Assert.assertEquals(4, req.numberOfUseCaseSteps());

    // An unconditional step keeps a null condition
    Assert.assertEquals("1", req.getUseCaseStep(0).getId());
    Assert.assertEquals(UseCaseStep.UseCaseStepType.UserStep, req.getUseCaseStep(0).getStepType());
    Assert.assertEquals("select a payment method", req.getUseCaseStep(0).getContent());
    Assert.assertNull(req.getUseCaseStep(0).getCondition());

    // Two responses share an id and are told apart by their conditions
    Assert.assertEquals("1", req.getUseCaseStep(1).getId());
    Assert.assertEquals(UseCaseStep.UseCaseStepType.SystemResponse, req.getUseCaseStep(1).getStepType());
    Assert.assertEquals("card accepted", req.getUseCaseStep(1).getCondition());
    Assert.assertEquals("confirm the order", req.getUseCaseStep(1).getContent());

    Assert.assertEquals("1", req.getUseCaseStep(2).getId());
    Assert.assertEquals(UseCaseStep.UseCaseStepType.SystemResponse, req.getUseCaseStep(2).getStepType());
    Assert.assertEquals("card declined", req.getUseCaseStep(2).getCondition());
    Assert.assertEquals("ask for another card", req.getUseCaseStep(2).getContent());

    Assert.assertEquals("2", req.getUseCaseStep(3).getId());
    Assert.assertEquals("collect the receipt", req.getUseCaseStep(3).getContent());
    Assert.assertNull(req.getUseCaseStep(3).getCondition());
  }

  //Issue 2378 (Extended Use Case syntax)
  @Test
  public void ReqUseCaseExtendedAll()
  {
    assertNoWarningsParse("457_ReqUseCaseExtendedAll.ump");
    Requirement req = model.getAllRequirements().get("UC10");
    Assert.assertNotNull(req);
    Assert.assertEquals("useCase", req.getLanguage());
    Assert.assertEquals("", req.getStatement());

    Assert.assertEquals("returning customer", req.getWho());
    Assert.assertEquals("a saved address exists", req.getWhen());
    Assert.assertEquals("check out quickly", req.getWhat());
    Assert.assertEquals("avoid retyping delivery details", req.getWhy());

    Assert.assertEquals(1, req.numberOfParentUseCases());
    Assert.assertEquals("UC1", req.getParentUseCase(0));

    Assert.assertEquals(2, req.numberOfIncludedUseCases());
    Assert.assertEquals("UC2", req.getIncludedUseCase(0));
    Assert.assertEquals("UC3", req.getIncludedUseCase(1));

    Assert.assertEquals(3, req.numberOfUseCaseSteps());
    Assert.assertEquals("confirm the saved address", req.getUseCaseStep(0).getContent());
    Assert.assertNull(req.getUseCaseStep(0).getCondition());
    Assert.assertEquals("address still valid", req.getUseCaseStep(1).getCondition());
    Assert.assertEquals("show the order summary", req.getUseCaseStep(1).getContent());
    Assert.assertEquals("pay", req.getUseCaseStep(2).getContent());
  }

  //Issue 2378 (Extended Use Case syntax)
  @Test
  public void ReqUsecaseExtendedAliasLowercase()
  {
    assertNoWarningsParse("457_ReqUsecaseExtendedAlias.ump");
    Requirement req = model.getAllRequirements().get("UC11");
    Assert.assertNotNull(req);
    Assert.assertEquals("useCase", req.getLanguage());

    Assert.assertEquals(1, req.numberOfParentUseCases());
    Assert.assertEquals("UC1", req.getParentUseCase(0));
    Assert.assertEquals(1, req.numberOfIncludedUseCases());
    Assert.assertEquals("UC2", req.getIncludedUseCase(0));

    Assert.assertEquals(1, req.numberOfUseCaseSteps());
    Assert.assertEquals("express lane open", req.getUseCaseStep(0).getCondition());
    Assert.assertEquals("skip the queue", req.getUseCaseStep(0).getContent());
  }

  //Issue 2378 (Extended Use Case syntax)
  @Test
  public void ReqNormalStillWorksAfterUseCaseExtensions()
  {
    assertNoWarningsParse("457_ReqNormalStillWorksAfterUseCaseExtensions.ump");

    // include and isA are only use case keywords; a plain requirement keeps them as text
    Requirement plain = model.getAllRequirements().get("R1");
    Assert.assertNotNull(plain);
    Assert.assertEquals("", plain.getLanguage());
    // A plain requirement keeps its body verbatim, indentation included
    Assert.assertEquals("include the applicable tax;\n  isA legal obligation;", plain.getStatement());
    Assert.assertEquals(0, plain.numberOfIncludedUseCases());
    Assert.assertEquals(0, plain.numberOfParentUseCases());

    Requirement useCase = model.getAllRequirements().get("UC12");
    Assert.assertNotNull(useCase);
    Assert.assertEquals(1, useCase.numberOfParentUseCases());
    Assert.assertEquals("UC1", useCase.getParentUseCase(0));
  }
  //Issue 2523
  @Test
  public void ReqUseCaseUnknownReference401()
  {
    assertHasWarningsParse("457_ReqUseCaseUnknownReference401.ump", 401);

    // UC1 is defined, so only UC98 from isA and UC99 from include are reported
    Assert.assertEquals(2, parser.getParseResult().numberOfErrorMessages());
    Assert.assertEquals(401, parser.getParseResult().getErrorMessage(1).getErrorType().getErrorCode());
    String messages = parser.getParseResult().getErrorMessage(0).getFormattedMessage()
      + parser.getParseResult().getErrorMessage(1).getFormattedMessage();
    Assert.assertTrue(messages.contains("UC98"));
    Assert.assertTrue(messages.contains("UC99"));
  }
  //Issue 2484 (EARS)
  @Test
  public void ReqEarsPlain()
  {
    assertNoWarningsParse("458_ReqEarsPlain.ump");
    Requirement req = model.getAllRequirements().get("E7");
    Assert.assertEquals("ears", req.getLanguage());
    Assert.assertEquals("When the power fails, the controller shall close the valve.", req.getStatement());
    Assert.assertFalse(req.hasStructuredEarsFields());
    // A free-text ears requirement is shown as written
    Assert.assertEquals("When the power fails, the controller shall close the valve.", req.getDisplayStatement());
  }
  //Issue 2484 (EARS)
  @Test
  public void ReqEarsPatterns()
  {
    assertNoWarningsParse("458_ReqEarsPatterns.ump");

    Requirement ubiquitous = model.getAllRequirements().get("E1");
    Assert.assertNotNull(ubiquitous);
    Assert.assertEquals("", ubiquitous.getStatement());
    Assert.assertEquals("mobile phone", ubiquitous.getEarsSystem());
    Assert.assertEquals("have a mass of less than 150 grams", ubiquitous.getEarsShall());
    Assert.assertNull(ubiquitous.getEarsWhen());

    Requirement eventDriven = model.getAllRequirements().get("E2");
    Assert.assertEquals("mute is selected", eventDriven.getEarsWhen());
    // The EARS trigger is kept apart from the userStory when field
    Assert.assertNull(eventDriven.getWhen());

    Assert.assertEquals("there is no card in the ATM", model.getAllRequirements().get("E3").getEarsWhile());
    Assert.assertEquals("the car has a sunroof", model.getAllRequirements().get("E4").getEarsWhere());
    Assert.assertEquals("an invalid credit card number is entered", model.getAllRequirements().get("E5").getEarsIf());

    Requirement complex = model.getAllRequirements().get("E6");
    Assert.assertEquals("ears", complex.getLanguage());
    Assert.assertEquals("the aircraft has thrust reversers", complex.getEarsWhere());
    Assert.assertEquals("the aircraft is on ground", complex.getEarsWhile());
    Assert.assertEquals("reverse thrust is commanded", complex.getEarsWhen());
    Assert.assertEquals("an engine has failed", complex.getEarsIf());
    Assert.assertEquals("engine control system", complex.getEarsSystem());
    Assert.assertEquals("enable reverse thrust on the working engine only", complex.getEarsShall());
  }
  //Issue 2484 (EARS)
  @Test
  public void ReqNormalStillWorksAfterEarsGrammar()
  {
    assertNoWarningsParse("458_ReqNormalStillWorksAfterEars.ump");
  }
  //Issue 2484 (EARS)
  @Test
  public void ReqEarsClauseLayout()
  {
    assertNoWarningsParse("458_ReqEarsClauseLayout.ump");
    Requirement req = model.getAllRequirements().get("E8");
    Assert.assertNotNull(req);
    Assert.assertEquals("", req.getStatement());

    // A clause spanning several lines is read as one line
    Assert.assertEquals("the vault door is open", req.getEarsWhile());
    // Clauses sharing a line, with or without a space before the brace
    Assert.assertEquals("the alarm is armed", req.getEarsWhen());
    Assert.assertEquals("sound the alarm", req.getEarsShall());
    Assert.assertEquals("the siren fails", req.getEarsIf());
    Assert.assertEquals("vault controller", req.getEarsSystem());

    // Braces inside a clause are kept
    Requirement nested = model.getAllRequirements().get("E9");
    Assert.assertNotNull(nested);
    Assert.assertEquals("show {status} on the screen", nested.getEarsShall());
  }
  //Issue 2484 (EARS)
  @Test
  public void ReqEarsFreeText()
  {
    assertNoWarningsParse("458_ReqEarsFreeText.ump");
    Requirement req = model.getAllRequirements().get("E10");
    Assert.assertNotNull(req);

    // Text outside the clauses is kept as the statement
    Assert.assertEquals("Rationale: avoids reverse thrust in flight.\nSee the safety case.", req.getStatement());
    Assert.assertEquals("the aircraft is on ground", req.getEarsWhile());
    Assert.assertEquals("reverse thrust is commanded", req.getEarsWhen());
    Assert.assertEquals("enable reverse thrust", req.getEarsShall());
  }
  //Issue 2484 (EARS)
  @Test
  public void ReqEarsCombinedOccurrences()
  {
    // No warning 410, since the second occurrence supplies the shall clause
    assertNoWarningsParse("458_ReqEarsCombinedOccurrences.ump");
    Requirement req = model.getAllRequirements().get("E12");
    Assert.assertNotNull(req);
    Assert.assertEquals("ears", req.getLanguage());

    Assert.assertEquals("the door is closed and the alarm is off", req.getEarsWhile());
    Assert.assertEquals("the button is pressed", req.getEarsWhen());
    Assert.assertEquals("open the door and turn on the light", req.getEarsShall());
  }
  //Issue 2484 (EARS)
  @Test
  public void ReqEarsMissingShall410()
  {
    assertHasWarningsParse("458_ReqEarsMissingShall410.ump", 410);

    // Only E13 and E15 lack a response, since an empty shall clause is ignored
    Assert.assertEquals(2, parser.getParseResult().numberOfErrorMessages());
    Assert.assertEquals(410, parser.getParseResult().getErrorMessage(1).getErrorType().getErrorCode());

    Requirement withoutShall = model.getAllRequirements().get("E13");
    Assert.assertEquals("the card is inserted", withoutShall.getEarsWhen());
    Assert.assertNull(withoutShall.getEarsShall());
    Assert.assertNull(model.getAllRequirements().get("E15").getEarsShall());
  }
  //Issue 2484 (EARS)
  @Test
  public void ReqEarsKeywordsAsText()
  {
    assertNoWarningsParse("458_ReqEarsKeywordsAsText.ump");

    Requirement ears = model.getAllRequirements().get("E16");
    Assert.assertNotNull(ears);
    Assert.assertFalse(ears.hasStructuredEarsFields());
    // A body with no clauses is kept verbatim, indentation included
    Assert.assertEquals("The alarm sounds when { it is armed } and shall { beep }\n  whenever { the door opens } systems { stay locked }", ears.getStatement());

    Requirement plain = model.getAllRequirements().get("R1");
    Assert.assertNotNull(plain);
    Assert.assertEquals("", plain.getLanguage());
    Assert.assertFalse(plain.hasStructuredEarsFields());
    Assert.assertEquals("when { the door opens }\n  shall { turn on the light }", plain.getStatement());
  }
  //Issue 2600 (acceptance criteria)
  @Test
  public void ReqAcceptancePlain()
  {
    assertNoWarningsParse("459_ReqAcceptancePlain.ump");
    Requirement req = model.getAllRequirements().get("AC7");
    Assert.assertEquals("acceptance", req.getLanguage());
    // A body with no clauses is kept as free text
    Assert.assertFalse(req.hasStructuredAcceptanceFields());
    Assert.assertEquals("Given a cart with one item, when the customer checks out, then an order is created.", req.getStatement());
  }
  //Issue 2600 (acceptance criteria)
  @Test
  public void ReqAcceptanceClauses()
  {
    assertNoWarningsParse("459_ReqAcceptanceClauses.ump");
    Assert.assertEquals("userStory", model.getAllRequirements().get("US1").getLanguage());
    Requirement req = model.getAllRequirements().get("AC1");
    Assert.assertEquals("acceptance", req.getLanguage());
    Assert.assertEquals("US1", req.getAcceptanceFor());
    Assert.assertEquals("the cart holds at least one item", req.getAcceptanceGiven());
    Assert.assertEquals("the customer checks out", req.getAcceptanceWhen());
    Assert.assertEquals("an order is created", req.getAcceptanceThen());
    Assert.assertEquals("", req.getStatement());
  }
  //Issue 2600 (acceptance criteria)
  @Test
  public void ReqAcceptanceOneLine()
  {
    assertNoWarningsParse("459_ReqAcceptanceOneLine.ump");
    // for and the clauses may share a line, and free text after them is kept
    Requirement req = model.getAllRequirements().get("AC2");
    Assert.assertEquals("US1", req.getAcceptanceFor());
    Assert.assertEquals("the cart is empty", req.getAcceptanceGiven());
    Assert.assertEquals("the customer checks out", req.getAcceptanceWhen());
    Assert.assertEquals("an error is shown", req.getAcceptanceThen());
    Assert.assertEquals("Agreed with the team.", req.getStatement());
  }
  //Issue 2600 (acceptance criteria)
  @Test
  public void ReqAcceptanceMissingThen411()
  {
    assertHasWarningsParse("459_ReqAcceptanceMissingThen411.ump", 411);
    // Only AC3 is reported, since AC4 is written as free text
    Assert.assertEquals(1, parser.getParseResult().numberOfErrorMessages());
    Assert.assertTrue(parser.getParseResult().getErrorMessage(0).getFormattedMessage().contains("AC3"));
  }
  //Issue 2600 (acceptance criteria)
  @Test
  public void ReqAcceptanceUnknownFor401()
  {
    assertHasWarningsParse("459_ReqAcceptanceUnknownFor401.ump", 401);
    Assert.assertEquals(1, parser.getParseResult().numberOfErrorMessages());
    Assert.assertTrue(parser.getParseResult().getErrorMessage(0).getFormattedMessage().contains("US9"));
  }
  //Issue 2600 (acceptance criteria)
  @Test
  public void ReqAcceptanceCombinedOccurrences()
  {
    assertNoWarningsParse("459_ReqAcceptanceCombinedOccurrences.ump");
    // A clause given in several occurrences is joined with and; then comes from the second one
    Requirement req = model.getAllRequirements().get("AC6");
    Assert.assertEquals("the cart holds an item and the customer is signed in", req.getAcceptanceGiven());
    Assert.assertEquals("the customer checks out", req.getAcceptanceWhen());
    Assert.assertEquals("an order is created", req.getAcceptanceThen());
  }
  //Issue 2600 (acceptance criteria)
  @Test
  public void ReqNormalStillWorksAfterAcceptanceGrammar()
  {
    assertNoWarningsParse("459_ReqNormalStillWorksAfterAcceptance.ump");
  }
  //Issue 2578 (spreadsheet requirements)
  @Test
  public void ReqSpreadsheet()
  {
    assertNoWarningsParse("459_ReqSpreadsheet.ump");
    Requirement req = model.getAllRequirements().get("Budget");
    Assert.assertEquals("spreadsheet", req.getLanguage());
    Assert.assertEquals("https://docs.google.com/spreadsheets/d/1AbC/edit", req.getStatement());
  }
  //Issue 2578 (spreadsheet requirements)
  @Test
  public void ReqSpreadsheetNotUrl412()
  {
    parseWarnings("459_ReqSpreadsheetNotUrl412.ump");
    // Budget has no URL and Inventory has two; Prices is valid
    Assert.assertEquals(2, parser.getParseResult().numberOfErrorMessages());
    String messages = "";
    for (int i = 0; i < 2; i++)
    {
      Assert.assertEquals(412, parser.getParseResult().getErrorMessage(i).getErrorType().getErrorCode());
      messages += parser.getParseResult().getErrorMessage(i).getFormattedMessage();
    }
    Assert.assertTrue(messages.contains("Budget") && messages.contains("Inventory"));
    Assert.assertFalse(messages.contains("Prices"));
  }
  @Test
  public void associationName()
  {
    assertParse("009_externalNamedAssociation.ump");

    Association as = model.getAssociation(0);
    Assert.assertEquals("Counsellor",as.getName());
  }

  @Test
  public void compositionType() {
	  assertSimpleParse("009_externalNamedComposition.ump");
	  Association as1 = model.getAssociation(0);
	  Assert.assertTrue(as1.getIsLeftComposition() && !as1.getIsRightComposition() && as1.getIsLeftNavigable() && as1.getIsRightNavigable());

	  Association as2 = model.getAssociation(1);
	  Assert.assertTrue(!as2.getIsLeftComposition() && as2.getIsRightComposition() && as2.getIsLeftNavigable() && as2.getIsRightNavigable());

  }

  @Test
  public void singletonToOneAssociation()
  {
	  assertHasWarningsParse("009_singletonToOneAssociation.ump", new Position("009_singletonToOneAssociation.ump",3,1,29));
  }

  @Test
  public void associationWithUnknownClass()
  {
    assertFailedParse("009_associationWithUnknownClass.ump", new Position("009_associationWithUnknownClass.ump",7,15,53));
  }

  @Test
  public void associationWithClassAndInterface(){
	  assertSimpleParse("009_associationWithInterfaceUnidirectional.ump");
	  assertFailedParse("009_associationWithInterfaceBidirectional.ump", 20);
	  assertFailedParse("009_associationNonExistentInterface.ump",5);
  }

  @Test
  public void externalAssociationWithUnknownClass()
  {
    assertFailedParse("009_externalAssociationWithUnknownClass.ump", 31, 0);
    assertFailedParse("009_externalAssociationWithUnknownClass.ump", 5, 1);
  }

  @Test
  public void externalAssociationWithUnknownClassSecondPosition()
  {
     assertFailedParse("009_externalAssociationWithUnknownClassSecond.ump", new Position("009_externalAssociationWithUnknownClassSecond.ump",6,23,58));
  }

  @Test
  public void association()
  {
    assertParse("009_association.ump");

    UmpleClass aClass = model.getUmpleClass("Student");
    AssociationVariable variable = aClass.getAssociationVariable("aMentor");
    Assert.assertEquals(0,variable.getMultiplicity().getLowerBound());
    Assert.assertEquals(1,variable.getMultiplicity().getUpperBound());
    Assert.assertEquals("Mentor",variable.getType());
    Assert.assertEquals("aMentor",variable.getName());
    Assert.assertEquals(true,variable.getIsNavigable());

    AssociationVariable relatedVariable = variable.getRelatedAssociation();
    Assert.assertEquals(2,relatedVariable.getMultiplicity().getLowerBound());
    Assert.assertEquals(3,relatedVariable.getMultiplicity().getUpperBound());
    Assert.assertEquals("Student",relatedVariable.getType());
    Assert.assertEquals("students",relatedVariable.getName());
    Assert.assertEquals(true,relatedVariable.getIsNavigable());

    UmpleClass mentorClass = model.getUmpleClass("Mentor");
    Assert.assertEquals(relatedVariable, mentorClass.getAssociationVariable("students"));
    Assert.assertEquals(variable, mentorClass.getAssociationVariable("students").getRelatedAssociation());


    List<Association> iter = model.getAssociations();
    Assert.assertEquals(2,iter.size());
    Association one = iter.get(0);
    Association two = iter.get(1);

    Assert.assertEquals(2,one.getEnd(0).getMultiplicity().getLowerBound());
    Assert.assertEquals(3,one.getEnd(0).getMultiplicity().getUpperBound());
    Assert.assertEquals("students",one.getEnd(0).getRoleName());
    Assert.assertEquals("Student",one.getEnd(0).getClassName());
    Assert.assertEquals("Mentor",one.getEnd(0).getReferenceToClassName());

    Assert.assertEquals(0,one.getEnd(1).getMultiplicity().getLowerBound());
    Assert.assertEquals(1,one.getEnd(1).getMultiplicity().getUpperBound());
    Assert.assertEquals("aMentor",one.getEnd(1).getRoleName());
    Assert.assertEquals("Mentor",one.getEnd(1).getClassName());
    Assert.assertEquals("Student",one.getEnd(1).getReferenceToClassName());

    Assert.assertEquals(0,two.getEnd(0).getMultiplicity().getLowerBound());
    Assert.assertEquals(-1,two.getEnd(0).getMultiplicity().getUpperBound());
    Assert.assertEquals("me",two.getEnd(0).getRoleName());
    Assert.assertEquals("Student",two.getEnd(0).getClassName());
    Assert.assertEquals("Student",two.getEnd(0).getReferenceToClassName());

    Assert.assertEquals(0,two.getEnd(1).getMultiplicity().getLowerBound());
    Assert.assertEquals(-1,two.getEnd(1).getMultiplicity().getUpperBound());
    Assert.assertEquals("them",two.getEnd(1).getRoleName());
    Assert.assertEquals("Student",two.getEnd(1).getClassName());
    Assert.assertEquals("Student",two.getEnd(1).getReferenceToClassName());
  }

  @Test
  public void association_invalidMultiplicityOutOfOrder()
  {
    assertFailedParse("009_association_multiplicityOutOfOrder.ump", new Position("009_association_multiplicityOutOfOrder.ump",4,2,19));
  }

  @Test
  public void invalidMultiplicity()
  {
    assertFailedParse("009_zeroMultiplicity.ump", 4);
  }


  @Test
  public void association_external()
  {
    assertParse("009_externalAssociation.ump");

    UmpleClass aClass = model.getUmpleClass("Student");
    AssociationVariable variable = aClass.getAssociationVariable("myMentor");
    Assert.assertEquals(6,variable.getMultiplicity().getLowerBound());
    Assert.assertEquals(9,variable.getMultiplicity().getUpperBound());
    Assert.assertEquals("Mentor",variable.getType());
    Assert.assertEquals("myMentor",variable.getName());
    Assert.assertEquals(true,variable.getIsNavigable());

    AssociationVariable relatedVariable = variable.getRelatedAssociation();
    Assert.assertEquals(4,relatedVariable.getMultiplicity().getLowerBound());
    Assert.assertEquals(5,relatedVariable.getMultiplicity().getUpperBound());
    Assert.assertEquals("Student",relatedVariable.getType());
    Assert.assertEquals("students",relatedVariable.getName());
    Assert.assertEquals(true,relatedVariable.getIsNavigable());

    UmpleClass mentorClass = model.getUmpleClass("Mentor");
    Assert.assertEquals(relatedVariable, mentorClass.getAssociationVariable("students"));
    Assert.assertEquals(variable, mentorClass.getAssociationVariable("students").getRelatedAssociation());

    List<Association> iter = model.getAssociations();
    Assert.assertEquals(2,iter.size());
    Association one = iter.get(0);
    Association two = iter.get(1);

    Assert.assertEquals(4,one.getEnd(0).getMultiplicity().getLowerBound());
    Assert.assertEquals(5,one.getEnd(0).getMultiplicity().getUpperBound());
    Assert.assertEquals("students",one.getEnd(0).getRoleName());
    Assert.assertEquals("Student",one.getEnd(0).getClassName());
    Assert.assertEquals("Mentor",one.getEnd(0).getReferenceToClassName());

    Assert.assertEquals(6,one.getEnd(1).getMultiplicity().getLowerBound());
    Assert.assertEquals(9,one.getEnd(1).getMultiplicity().getUpperBound());
    Assert.assertEquals("myMentor",one.getEnd(1).getRoleName());
    Assert.assertEquals("Mentor",one.getEnd(1).getClassName());
    Assert.assertEquals("Student",one.getEnd(1).getReferenceToClassName());

    Assert.assertEquals(0,two.getEnd(0).getMultiplicity().getLowerBound());
    Assert.assertEquals(-1,two.getEnd(0).getMultiplicity().getUpperBound());
    Assert.assertEquals("me",two.getEnd(0).getRoleName());
    Assert.assertEquals("Student",two.getEnd(0).getClassName());
    Assert.assertEquals("Student",two.getEnd(0).getReferenceToClassName());

    Assert.assertEquals(0,two.getEnd(1).getMultiplicity().getLowerBound());
    Assert.assertEquals(-1,two.getEnd(1).getMultiplicity().getUpperBound());
    Assert.assertEquals("them",two.getEnd(1).getRoleName());
    Assert.assertEquals("Student",two.getEnd(1).getClassName());
    Assert.assertEquals("Student",two.getEnd(1).getReferenceToClassName());
  }

  @Test
  public void oneWayAssociation()
  {
    assertParse("009_oneWayAssociation.ump");

    UmpleClass aClass = model.getUmpleClass("Student");
    AssociationVariable variable = aClass.getAssociationVariable("mentor");
    Assert.assertEquals(0,variable.getMultiplicity().getLowerBound());
    Assert.assertEquals(1,variable.getMultiplicity().getUpperBound());
    Assert.assertEquals("Mentor",variable.getType());
    Assert.assertEquals("mentor",variable.getName());
    Assert.assertEquals(true,variable.getIsNavigable());

    AssociationVariable relatedVariable = variable.getRelatedAssociation();
    Assert.assertEquals(0,relatedVariable.getMultiplicity().getLowerBound());
    Assert.assertEquals(1,relatedVariable.getMultiplicity().getUpperBound());
    Assert.assertEquals("Student",relatedVariable.getType());
    Assert.assertEquals("student",relatedVariable.getName());
    Assert.assertEquals(false,relatedVariable.getIsNavigable());

    UmpleClass mentorClass = model.getUmpleClass("Mentor");
    Assert.assertEquals(relatedVariable, mentorClass.getAssociationVariable("student"));
    Assert.assertEquals(variable, mentorClass.getAssociationVariable("student").getRelatedAssociation());

  }

  @Test
  public void otherWayAssociation()
  {
    assertParse("009_otherWayAssociation.ump");

    UmpleClass aClass = model.getUmpleClass("Student");
    AssociationVariable variable = aClass.getAssociationVariable("mentor");
    Assert.assertEquals(0,variable.getMultiplicity().getLowerBound());
    Assert.assertEquals(1,variable.getMultiplicity().getUpperBound());
    Assert.assertEquals("Mentor",variable.getType());
    Assert.assertEquals("mentor",variable.getName());
    Assert.assertEquals(false,variable.getIsNavigable());

    AssociationVariable relatedVariable = variable.getRelatedAssociation();
    Assert.assertEquals(0,relatedVariable.getMultiplicity().getLowerBound());
    Assert.assertEquals(1,relatedVariable.getMultiplicity().getUpperBound());
    Assert.assertEquals("Student",relatedVariable.getType());
    Assert.assertEquals("student",relatedVariable.getName());
    Assert.assertEquals(true,relatedVariable.getIsNavigable());

    UmpleClass mentorClass = model.getUmpleClass("Mentor");
    Assert.assertEquals(relatedVariable, mentorClass.getAssociationVariable("student"));
    Assert.assertEquals(variable, mentorClass.getAssociationVariable("student").getRelatedAssociation());

  }

  @Test
  public void association_nonZeroReflexiveAssociation()
  {
    assertFailedParse("009_nonZeroReflexiveAssociation.ump", new Position("009_nonZeroReflexiveAssociation.ump",5,10,28));
  }



  @Test
  public void symmetricReflexiveAssociation()
  {
    assertParse("009_reflexiveSymmetricAssociation.ump");

    UmpleClass aClass = model.getUmpleClass("Student");
    AssociationVariable variable = aClass.getAssociationVariable("partner");

    Assert.assertEquals(true,variable.isSymmetricReflexive());
  }

  @Test
  public void multipleSymmetricReflexiveAssociations()
  {
    assertParse("009_multipleSymmetricReflexiveAssociations.ump");
  }

  @Test
  public void symmetricReflexiveAssociationError19()
  {
    assertFailedParse("009_symmetricReflexiveAssociationError19.ump", 19);
  }

  @Test
  public void symmetricReflexiveAssociationError23()
  {
    assertFailedParse("009_symmetricReflexiveAssociationError23.ump", 23);
  }

  @Test
  public void associationByItself()
  {
    assertParse("009_associationByItself.ump");

    List<Association> iter = model.getAssociations();
    Assert.assertEquals(2,iter.size());
    Association one = iter.get(0);
    Association two = iter.get(1);

    Assert.assertEquals(0, one.getEnd(0).getMultiplicity().getLowerBound());
    Assert.assertEquals(1, one.getEnd(0).getMultiplicity().getUpperBound());
    Assert.assertEquals("aStudent", one.getEnd(0).getRoleName());
    Assert.assertEquals("Student", one.getEnd(0).getClassName());
    Assert.assertEquals(0, one.getEnd(1).getMultiplicity().getLowerBound());
    Assert.assertEquals(1, one.getEnd(1).getMultiplicity().getUpperBound());
    Assert.assertEquals("aMentor", one.getEnd(1).getRoleName());
    Assert.assertEquals("Mentor", one.getEnd(1).getClassName());
    Assert.assertEquals(true, one.getIsLeftNavigable());
    Assert.assertEquals(true, one.getIsRightNavigable());

    Assert.assertEquals(0, two.getEnd(0).getMultiplicity().getLowerBound());
    Assert.assertEquals(-1, two.getEnd(0).getMultiplicity().getUpperBound());
    Assert.assertEquals("events", two.getEnd(0).getRoleName());
    Assert.assertEquals("Event", two.getEnd(0).getClassName());
    Assert.assertEquals(0, two.getEnd(1).getMultiplicity().getLowerBound());
    Assert.assertEquals(-1, two.getEnd(1).getMultiplicity().getUpperBound());
    Assert.assertEquals("locations", two.getEnd(1).getRoleName());
    Assert.assertEquals("Location", two.getEnd(1).getClassName());
    Assert.assertEquals(true, two.getIsLeftNavigable());
    Assert.assertEquals(true, two.getIsRightNavigable());

  }

  @Test
  public void reflexiveCasesNoError21()
  {
    assertSimpleParse("009_ReflexiveDirectedManyRightRole.ump");
    assertSimpleParse("009_ReflexiveDirectedZeroOneRightRole.ump");
    assertSimpleParse("009_ReflexiveDirectedZeroOneSeparateAssocRightRole.ump");
    assertSimpleParse("009_ReflexiveNonDirectedManyRightRole.ump");
    assertSimpleParse("009_ReflexiveNonDirectedManySymmetricRightRole.ump");
    assertSimpleParse("009_ReflexiveNonDirectedZeroOneRightRole.ump");
    assertSimpleParse("009_ReflexiveNonDirectedZeroOneSeparateAssocRightRole.ump");
    assertSimpleParse("009_ReflexiveNonDirectedZeroOneSymmetricRightRole.ump");
  }

  @Test
  public void reflexiveAndError21CasesDirected()
  {
    assertFailedParse("009_ReflexiveDirectedManyError21.ump",21);
    assertFailedParse("009_ReflexiveDirectedZeroOneError21.ump",21);
    assertFailedParse("009_ReflexiveDirectedZeroOneReverseError21.ump",21);
    assertFailedParse("009_ReflexiveDirectedZeroOneSeparateAssocError21.ump",21);
  }

  @Test
  public void reflexiveAndError21CasesNonDirected()
  {
    assertFailedParse("009_ReflexiveNonDirectedManyError21.ump",21);
    assertFailedParse("009_ReflexiveNonDirectedManySeparateAssocError21.ump",21);
    assertFailedParse("009_ReflexiveNonDirectedZeroOneError21.ump",21);
    assertFailedParse("009_ReflexiveNonDirectedZeroOneSeparateAssocError21.ump",21);
  }

  @Test
  public void TestReservedRoleNameError32() {
	  assertFailedParse("009_ReflexiveReservedRoleNameError32.ump",32);
  }

  @Test
  public void TestInvalidAssociationRoleNameError120() {
    assertFailedParse("2341_invalidAssociationRoleName.ump",120);
  }

  @Test
  public void TestAssociationRoleNameWarning121() {
      assertHasWarningsParse("2341_roleNameUppercaseWarning.ump",121);
  }

  @Test
  public void associationClass2()
  {
    String input = SampleFileWriter.readContent(new File(pathToInput, "010_associationClass2.ump"));
    parser = UmpleParserFactory.create(umpleParserName,true);
    boolean answer = parser.parse("associationClassDefinition", input).getWasSuccess();
    Assert.assertEquals(true,answer);
  }

  @Test
  public void associationClassMultipleDefinitions()
  {
	assertParse("010_associationClassMultipleDefinitions.ump");
	UmpleClass associationClass = model.getUmpleClass("Relationship");
    Coordinate position = new Coordinate(1,2,3,4);

	Assert.assertEquals(position.getX(), associationClass.getCoordinates().getX());
    Assert.assertEquals(position.getY(), associationClass.getCoordinates().getY());
    Assert.assertEquals(position.getWidth(), associationClass.getCoordinates().getWidth());
    Assert.assertEquals(position.getHeight(), associationClass.getCoordinates().getHeight());
  }

  @Test
  public void associationClassAdditionalAssociations()
  {
    assertParse("010_associationClassOtherAssociations.ump");

    UmpleClass votes = model.getUmpleClass("VotesInPoll");
    Assert.assertEquals(3,votes.numberOfAssociationVariables());

  }

  @Test
  public void associationClassMissingLeft()
  {
    assertFailedParse("010_associationClassMissingLeft.ump", new Position("010_associationClassMissingLeft.ump",1,0,0));
  }

  @Test
  public void associationClassMissingRight()
  {
    assertFailedParse("010_associationClassMissingRight.ump", new Position("010_associationClassMissingRight.ump",2,0,1));
  }

  @Test
  public void associationClass()
  {
    assertParse("010_associationClass.ump");

    UmpleClass aClass = model.getUmpleClass("Ticket");

    Assert.assertEquals("example",aClass.getPackageName());
    Assert.assertEquals("Thing", aClass.getExtendsClass().getName());
    Assert.assertTrue(aClass.getExtraCode().contains("public int one() {return 1;}"));
    //Replaced in favor of above line due to // line comments being added:
    //Assert.assertEquals("public int one() {return 1;}",aClass.getExtraCode());
    Assert.assertEquals("name",aClass.getAttribute("name").getName());
    Assert.assertEquals("type",aClass.getAttribute("type").getName());

    AssociationVariable av1 = aClass.getAssociationVariable("event");
    Assert.assertEquals(1,av1.getMultiplicity().getLowerBound());
    Assert.assertEquals(1,av1.getMultiplicity().getUpperBound());
    Assert.assertEquals("event",av1.getName());
    Assert.assertEquals("Event", av1.getType());

    AssociationVariable relatedAv1 = av1.getRelatedAssociation();
    Assert.assertEquals(0,relatedAv1.getMultiplicity().getLowerBound());
    Assert.assertEquals(-1,relatedAv1.getMultiplicity().getUpperBound());
    Assert.assertEquals("tickets",relatedAv1.getName());
    Assert.assertEquals("Ticket", relatedAv1.getType());

    AssociationVariable av2 = aClass.getAssociationVariable("location");
    Assert.assertEquals(1,av2.getMultiplicity().getLowerBound());
    Assert.assertEquals(1,av2.getMultiplicity().getUpperBound());
    Assert.assertEquals("location",av2.getName());
    Assert.assertEquals("Location", av2.getType());

    AssociationVariable relatedAv2 = av2.getRelatedAssociation();
    Assert.assertEquals(0,relatedAv2.getMultiplicity().getLowerBound());
    Assert.assertEquals(-1,relatedAv2.getMultiplicity().getUpperBound());
    Assert.assertEquals("tickets",relatedAv2.getName());
    Assert.assertEquals("Ticket", relatedAv2.getType());

    List<Association> iter = model.getAssociations();
    Assert.assertEquals(2,iter.size());
    
    assertParse("010_associationClassWithMultipleAssocToSameClassOneSetRoleName.ump");
    assertParse("010_associationClassWithMultipleAssocToSameClassWithRoleName.ump");
    
    assertFailedParse("010_associationClassWithMultipleAssocToSameClassWithNOOtherRoleName.ump",19);
    assertFailedParse("010_associationClassWithMultipleAssocToSameClassWithNORoleName.ump",19);
    assertFailedParse("010_associationClassWithMultipleAssocToSameClassWithSingleRoleName.ump",19);
  }

  @Test
  public void associationClassNewSyntax()
  {
    assertParse("010_associationClassNewSyntaxAssociation.ump");
  }

  @Test
  public void associationClassSeveralAssociationsAttributes()
  {
    assertParse("010_associationClassSeveralAssociationsAttributes.ump");
    Assert.assertEquals(6,model.getAssociations().size());
    UmpleClass aClass = model.getUmpleClass("G");
    Assert.assertEquals(6,aClass.numberOfAssociationVariables());
    Assert.assertEquals(5,aClass.numberOfAttributes());
  }

  @Test
  public void AssociationClassCreatesKeyIfMissing()
  {
    assertParse("010_associationClass.ump");

    AssociationClass aClass = (AssociationClass)model.getUmpleClass("Ticket");
    Assert.assertEquals("Ticket", aClass.getName());
    Assert.assertEquals("Event", aClass.getAssociatedTo(0).getEnd(1).getClassName());
    Assert.assertEquals("event", aClass.getAssociatedTo(0).getEnd(1).getRoleName());
    Assert.assertEquals("Location", aClass.getAssociatedTo(1).getEnd(1).getClassName());
    Assert.assertEquals("location", aClass.getAssociatedTo(1).getEnd(1).getRoleName());

    Key key = aClass.getKey();
    Assert.assertEquals(true, key.isProvided());
    Assert.assertEquals(2, key.numberOfMembers());
    Assert.assertEquals("event", key.getMember(0));
    Assert.assertEquals("location", key.getMember(1));
    Assert.assertEquals(true, key.getIsInternal());
  }

  @Test
  public void AssociationClassKeyNoWarnings() {
    assertNoWarningsParse("010_associationClassProvidedCompleteKey.ump");
  }

  @Test
  public void AssociationClassIncompletKeyWarning()
  {
    assertHasWarningsParse("010_associationClassProvidedIncompleteKey.ump", 1011);
  }

  public void associationClassWithMultipleDefinications() {
    assertParse("010_associationClassWithMultipleDefinications.ump");
  }

  @Test
  public void inlineComments()
  {
    assertParse("013_inlineComments.ump");
  }

  @Test
  public void multilineComments()
  {
    assertParse("013_multilineComments.ump");
  }

  @Test
  public void attributesAndAssocations()
  {
    assertParse("012_attributesAndAssociations.ump");
  }

  /* Test to verify the isA relationship between classes and Interfaces*/
  @Test
  public void interfaceImplementation()
  {
	assertParse("014_interface_implementation.ump");

    UmpleClass aClass = model.getUmpleClass("Something");
    Assert.assertEquals("ISomething",aClass.getParentInterface(0).getName());

  }

  /* Test to verify the the methods inside an Interface*/
  @Test
  public void interfaceWithMethodAndParameters()
  {
	assertParse("014_interface_methodAndParam.ump");
  }

  @Test
  public void interfaceWithPosition()
  {
	assertParse("014_interface_position.ump");
  }

  /* Test to verify the the methods WITH NO parameters inside an Interface*/
  @Test
  public void interfaceWithMethodAndNOTParameters()
  {
	assertParse("014_interface_methodNoParam.ump");
  }


  /* Test to verify the the constants inside an Interface*/
  @Test
  public void interfaceWithConstants()
  {
	assertParse("014_interface_constant.ump");
  }

  /* Test to verify all Members (Constants and Methods)  inside an Interface*/
  @Test
  public void interfaceWithMultipleMembers()
  {
    assertParse("014_interface_allMembers.ump");
  }

  @Test
  public void interfaceClassDepend()
  {
    assertParse("014_interfaceDepend.ump");

    UmpleInterface aInterface = model.getUmpleInterface("IMe");
    Assert.assertEquals(1,aInterface.numberOfDepends());
    Assert.assertEquals("java.util.*", aInterface.getDepend(0).getName());
  }

  /* Test to verify extra code inside interfaces*/
  @Test
  public void interfaceWithExtraCode()
  {
    assertParse("014_interface_extracode.ump");
  }


  @Test
  public void interfaceWithSingleIsA()
  {
    assertParse("014_interfaceImplements.ump");
    UmpleInterface child = model.getUmpleInterface("ISomething");
	  Assert.assertEquals("ISuper", child.getExtendsInterface(0).getName());
  }

  @Test
  public void interfaceWithMultipleIsA()
  {
    assertParse("014_interfaceMultipleImplements.ump");
    UmpleInterface child = model.getUmpleInterface("IOther");
	Assert.assertEquals("ISuper", child.getExtendsInterface(0).getName());
	Assert.assertEquals("IOtherSuper", child.getExtendsInterface(1).getName());
  }

  @Test
  public void classWithImplementedMethods()
  {
    assertParse("015_ClassWithImplementedMethods.ump");
  }

  //TODO: Not being parsed by meta model
  @Test @Ignore
  public void classWithMethods()
  {
    assertParse("015_classMethods.ump");

    UmpleClass s = model.getUmpleClass("Student");
    Assert.assertEquals(1,s.numberOfMethods());
    Method m = s.getMethod(0);
    Assert.assertEquals("getCode", m.getName());
    Assert.assertEquals("",s.getExtraCode());
  }

  @Test
  public void mixDifferentFiles()
  {
    assertParse("015_base.ump");

    UmpleClass aClass = model.getUmpleClass("Student");
    Assert.assertEquals("Student",aClass.getName());

    aClass = model.getUmpleClass("Mentor");
    Assert.assertEquals("Mentor",aClass.getName());
  }

  @Test
  public void classPosition()
  {
    assertParse("016_classPosition.ump");

    UmpleClass aClass = model.getUmpleClass("Student");
    Assert.assertEquals("Student",aClass.getName());
    Assert.assertEquals(new Coordinate(10,20,30,40),aClass.getCoordinates());
  }

  @Test
  public void classPosition_default()
  {
    assertParse("016_defaultClassPosition.ump");

    UmpleClass aClass = model.getUmpleClass("Student");
    Assert.assertEquals("Student",aClass.getName());
    Assert.assertEquals(new Coordinate(10,20,30,40),aClass.getCoordinates());
  }

  @Test
  public void positionAssociation()
  {
    assertParse("016_associationPosition.ump");

    Association assoc = model.getAssociations().get(0);
    Assert.assertEquals("Mentor__Student",assoc.getName());
    Assert.assertEquals(2, assoc.numberOfPositions());
    Assert.assertEquals(new Coordinate(1,2,0,0), assoc.getPosition(0));
    Assert.assertEquals(new Coordinate(3,4,0,0), assoc.getPosition(1));
  }

  @Test @Ignore
  public void positionAssociationClass_Mixin()
  {
    assertParse("016_associationClassMixinPosition.ump");

    Assert.assertEquals(3, model.numberOfUmpleClasses());

    UmpleClass aClass = model.getUmpleClass("Relationship");
    Assert.assertEquals("Relationship",aClass.getName());
    Assert.assertEquals(new Coordinate(10,20,30,40),aClass.getCoordinates());

    // make sure that "isWellDefined" is true
  }

  @Test @Ignore
  public void positionAssociationClass_NoAssociation()
  {
    assertParse("016_associationClassRelationshipNotDefined.ump");

    // fill me in with checks
    // make sure that "isWellDefined" is false
  }

  @Test
  public void positionUnknownAssociation()
  {
    assertParse("016_unknownAssociationPosition.ump");
    Assert.assertEquals(0, model.getAssociations().size());
  }

  @Test
  public void associationClassPosition()
  {
    assertParse("016_associationClassPosition.ump");

    UmpleClass aClass = model.getUmpleClass("Relationship");
    Assert.assertEquals("Relationship",aClass.getName());
    Assert.assertEquals(new Coordinate(10,20,30,40),aClass.getCoordinates());
  }

  @Test
  public void glossary()
  {
    assertParse("017_glossary.ump");
    Glossary g = model.getGlossary();
    Assert.assertEquals("entities",g.getPlural("entity"));
    Assert.assertEquals("entity",g.getSingular("entities"));
  }

  @Test
  public void cannotHaveDuplicateKeys()
  {
    assertParse("018_cannotHaveDuplicateKeys.ump");
    assertHasWarningsParse("018_cannotHaveDuplicateKeys.ump",new Position("018_cannotHaveDuplicateKeys.ump",9,2,62));
  }

  @Test
  public void cannotHaveKeyAndDefaultKey()
  {
    assertHasWarningsParse("018_cannotHaveKeyAndDefaultKey.ump",new Position("018_cannotHaveKeyAndDefaultKey.ump",8,2,55));
  }

  @Test
  public void keyCannotHaveDuplicateAttributes()
  {
    assertFailedParse("018_keyCannotHaveDuplicateAttributes.ump", 26);
  }

  @Test
  public void attributeInKeyNotDefinedInClass()
  {
    assertHasWarningsParse("018_attributeInKeyNotDefinedInClass.ump", 27);
  }

  @Test
  public void inheritedKeys()
  {
    assertParse("018_inheritedKeys.ump");
    assertHasNoWarningsParse("018_inheritedKeys.ump");
    UmpleClass mentor = model.getUmpleClass("Mentor");
    Key key = mentor.getKey();
    Assert.assertEquals(2,key.numberOfMembers());
    Assert.assertEquals("a", key.getMember(0));
    Assert.assertEquals("b", key.getMember(1));
  }

  @Test
  public void key()
  {
    assertParse("018_key.ump");

    UmpleClass student = model.getUmpleClass("Student");
    Key key = student.getKey();
    Assert.assertEquals(true, key.isProvided());
    Assert.assertEquals(2,key.numberOfMembers());
    Assert.assertEquals("id",key.getMember(0));
    Assert.assertEquals("name",key.getMember(1));

    UmpleClass mentor = model.getUmpleClass("Mentor");
    key = mentor.getKey();
    Assert.assertEquals(true, key.isProvided());
    Assert.assertEquals(1,key.numberOfMembers());
    Assert.assertEquals("employeeId",key.getMember(0));

    UmpleClass course = model.getUmpleClass("Course");
    key = course.getKey();
    Assert.assertEquals(true, key.isProvided());
    Assert.assertEquals(0,key.numberOfMembers());
    Assert.assertEquals(true,key.getIsDefault());
  }

  @Test
  public void keyWithInitializedAttribute()
  {
    assertHasWarningsParse("306_keyWithInitializedAttribute.ump", 45);
  }

  @Test
  public void beforeKeyword()
  {
    assertParse("019_before.ump");

    UmpleClass student = model.getUmpleClass("Student");
    Assert.assertEquals(1,student.numberOfCodeInjections());

    CodeInjection inject = student.getCodeInjection(0);
    Assert.assertEquals("before",inject.getType());
    Assert.assertEquals("setName",inject.getOperation());
    Assert.assertEquals("doSomething();",inject.getCode());
  }

  @Test
  public void afterKeyword()
  {
    assertParse("019_after.ump");

    UmpleClass student = model.getUmpleClass("Student");
    Assert.assertEquals(1,student.numberOfCodeInjections());

    CodeInjection inject = student.getCodeInjection(0);
    Assert.assertEquals("after",inject.getType());
    Assert.assertEquals("getName",inject.getOperation());
    Assert.assertEquals("notReallyPossible();",inject.getCode());
  }

  // Issue#1521
  @Test
  public void toplevelBefore()
  {
    assertSimpleParse("1521_toplevelBefore.ump");
    UmpleClass student = model.getUmpleClass("Student");
    Assert.assertEquals(1,student.numberOfCodeInjections());
    CodeInjection inject = student.getCodeInjection(0);
    Assert.assertEquals("before",inject.getType());
    Assert.assertEquals("setName",inject.getOperation());
    Assert.assertEquals("doSomething();",inject.getCode());
  }

  // Issue#1521
  @Test
  public void toplevelAndInclassAspects()
  {
    assertSimpleParse("1521_toplevelAndInclassAspects.ump");
    UmpleClass student = model.getUmpleClass("Student");
    Assert.assertEquals(2,student.numberOfCodeInjections());
    CodeInjection inject = student.getCodeInjection(1);
    CodeInjection inject2 = student.getCodeInjection(0);
    Assert.assertEquals("before",inject.getType());
    Assert.assertEquals("setName",inject.getOperation());
    Assert.assertEquals("doSomething();",inject.getCode());
    Assert.assertEquals("after",inject2.getType());
    Assert.assertEquals("setName",inject2.getOperation());
    Assert.assertEquals("//afterCodeInjection();",inject2.getCode());
  }

  // Issue#1521
  @Test
  public void toplevelAspectsForMixset()
  {
    assertSimpleParse("1521_toplevelAspectsForMixset.ump");
    UmpleClass x = model.getUmpleClass("X");
    Assert.assertEquals(1,x.numberOfCodeInjections());
    CodeInjection inject = x.getCodeInjection(0);
    Assert.assertEquals("after",inject.getType());
    Assert.assertEquals("setC",inject.getOperation());
    Assert.assertEquals("//this code will be injected",inject.getCode());
  }

  // Issue#1521
  @Test
  public void toplevelBeforeKeywordAtBegining()
  {
    assertSimpleParse("1521_toplevelBeforeKeywordAtBegining.ump");
    UmpleClass student = model.getUmpleClass("Student");  
    Assert.assertEquals(1,student.numberOfCodeInjections());
    CodeInjection inject = student.getCodeInjection(0);
    Assert.assertEquals("before",inject.getType());
    Assert.assertEquals("setName",inject.getOperation());
    Assert.assertEquals("doSomething();",inject.getCode());
  }

  // Issue#1521
  @Test
  public void toplevelBeforeForMultiClasses()
  {
    assertSimpleParse("1521_toplevelBeforeForMultiClasses.ump");
    UmpleClass student = model.getUmpleClass("Student");
    UmpleClass teacher = model.getUmpleClass("Teacher");
    Assert.assertEquals(1,student.numberOfCodeInjections());
    Assert.assertEquals(1,teacher.numberOfCodeInjections());
    CodeInjection inject = student.getCodeInjection(0);
    CodeInjection inject2 = teacher.getCodeInjection(0);
    Assert.assertEquals("before",inject.getType());
    Assert.assertEquals("setName",inject.getOperation());
    Assert.assertEquals("doSomething();",inject.getCode());
    Assert.assertEquals("before",inject2.getType());
    Assert.assertEquals("setName",inject2.getOperation());
    Assert.assertEquals("doSomething();",inject2.getCode());
  }

  // Issue#1521
  @Test
  public void toplevelAfterAsteriskKeyword()
  {
    assertSimpleParse("1521_toplevelAfterAsteriskKeyword.ump");
    UmpleClass student = model.getUmpleClass("Student");
    UmpleClass teacher = model.getUmpleClass("Teacher");
    UmpleClass employer = model.getUmpleClass("Employer");
    Assert.assertEquals(1,student.numberOfCodeInjections());
    Assert.assertEquals(1,teacher.numberOfCodeInjections());
    Assert.assertEquals(1,employer.numberOfCodeInjections());
    CodeInjection inject = student.getCodeInjection(0);
    CodeInjection inject2 = teacher.getCodeInjection(0);
    CodeInjection inject3 = employer.getCodeInjection(0);
    Assert.assertEquals("after",inject.getType());
    Assert.assertEquals("setName",inject.getOperation());
    Assert.assertEquals("doSomething();",inject.getCode());
    Assert.assertEquals("after",inject2.getType());
    Assert.assertEquals("setName",inject2.getOperation());
    Assert.assertEquals("doSomething();",inject2.getCode());
    Assert.assertEquals("after",inject3.getType());
    Assert.assertEquals("testFunction",inject3.getOperation());
    Assert.assertEquals("doSomething();",inject3.getCode());
  }

  // Issue#1521
  @Test
  public void toplevelInjectMultipleMethods()
  {
    assertSimpleParse("1521_toplevelInjectMultipleMethods.ump");

    UmpleClass a = model.getUmpleClass("A");
    Assert.assertEquals(4,a.numberOfCodeInjections());

    CodeInjection aInject1 = a.getCodeInjection(0);
    Assert.assertEquals("after",aInject1.getType());
    Assert.assertEquals("setX", aInject1.getOperation());
    Assert.assertEquals("//this code will be injected",aInject1.getCode());

    CodeInjection aInject2 = a.getCodeInjection(1);
    Assert.assertEquals("after",aInject2.getType());
    Assert.assertEquals("setY", aInject2.getOperation());
    Assert.assertEquals("//this code will be injected",aInject2.getCode());

    CodeInjection aInject3 = a.getCodeInjection(2);
    Assert.assertEquals("before",aInject3.getType());
    Assert.assertEquals("setX", aInject3.getOperation());
    Assert.assertEquals("//this code will be injected",aInject3.getCode());

    UmpleClass b = model.getUmpleClass("B");
    Assert.assertEquals(4,b.numberOfCodeInjections());

    CodeInjection bInject = b.getCodeInjection(0);
    Assert.assertEquals("after",bInject.getType());
    Assert.assertEquals("setX",bInject.getOperation());
    Assert.assertEquals("//this code will be injected",bInject.getCode());
  }

  // Issue#1521
  @Test
  public void toplevelAfterOnTrait()
  {
    assertSimpleParse("1521_toplevelAfterOnTrait.ump");

    UmpleClass a = model.getUmpleClass("toplevelAfterOnTraitClass");
    Assert.assertEquals(1,a.numberOfCodeInjections());

    CodeInjection aInject = a.getCodeInjection(0);
    Assert.assertEquals("after",aInject.getType());
    Assert.assertEquals("testFunction", aInject.getOperation());
    Assert.assertEquals("//this code will be injected",aInject.getCode());
  }

  // Issue#1521
  @Test
  public void toplevelAfterGlobClassName()
  {
    assertHasWarningsParse("1521_toplevelAfterGlobClassName.ump", 1012);
    assertSimpleParse("1521_toplevelAfterGlobClassName.ump");
    UmpleClass student1 = model.getUmpleClass("Student1");
    UmpleClass student2 = model.getUmpleClass("Student2");
    UmpleClass employer = model.getUmpleClass("Employer");
    Assert.assertEquals(1,student1.numberOfCodeInjections());
    Assert.assertEquals(1,student2.numberOfCodeInjections());
    Assert.assertEquals(0,employer.numberOfCodeInjections());
    CodeInjection inject = student1.getCodeInjection(0);
    CodeInjection inject2 = student2.getCodeInjection(0);
    Assert.assertEquals("after",inject.getType());
    Assert.assertEquals("setName",inject.getOperation());
    Assert.assertEquals("doSomething();",inject.getCode());
    Assert.assertEquals("after",inject2.getType());
    Assert.assertEquals("setName",inject2.getOperation());
    Assert.assertEquals("doSomething();",inject2.getCode());
  }

  // Issue#1521
  @Test
  public void toplevelAfterGlobOperationName()
  {
    assertSimpleParse("1521_toplevelAfterGlobOperationName.ump");
    UmpleClass student1 = model.getUmpleClass("Student1");
    UmpleClass student2 = model.getUmpleClass("Student2");
    UmpleClass employer = model.getUmpleClass("Employer");
    Assert.assertEquals(1,student1.numberOfCodeInjections());
    Assert.assertEquals(1,student2.numberOfCodeInjections());
    Assert.assertEquals(1,employer.numberOfCodeInjections());
    CodeInjection inject = student1.getCodeInjection(0);
    CodeInjection inject2 = student2.getCodeInjection(0);
    CodeInjection inject3 = employer.getCodeInjection(0);
    Assert.assertEquals("after",inject.getType());
    Assert.assertEquals("setName",inject.getOperation());
    Assert.assertEquals("doSomething();",inject.getCode());
    Assert.assertEquals("after",inject2.getType());
    Assert.assertEquals("setName",inject2.getOperation());
    Assert.assertEquals("doSomething();",inject2.getCode());
    Assert.assertEquals("after",inject3.getType());
    Assert.assertEquals("setAge",inject3.getOperation());
    Assert.assertEquals("doSomething();",inject3.getCode());
  }

  // Issue#1521
  @Test
  public void toplevelAfterGlobOperationNameOnTrait()
  {
    assertSimpleParse("1521_toplevelAfterGlobOperationNameOnTrait.ump");
    UmpleClass student1 = model.getUmpleClass("Student1");
    UmpleClass student2 = model.getUmpleClass("Student2");
    UmpleClass employer = model.getUmpleClass("Employer");
    Assert.assertEquals(1,student1.numberOfCodeInjections());
    Assert.assertEquals(2,student2.numberOfCodeInjections());
    Assert.assertEquals(1,employer.numberOfCodeInjections());
    CodeInjection inject = student1.getCodeInjection(0);
    CodeInjection inject2 = student2.getCodeInjection(0);
    CodeInjection inject3 = employer.getCodeInjection(0);
    CodeInjection inject4 = student2.getCodeInjection(1);
    Assert.assertEquals("after",inject.getType());
    Assert.assertEquals("setName",inject.getOperation());
    Assert.assertEquals("doSomething();",inject.getCode());
    Assert.assertEquals("after",inject2.getType());
    Assert.assertEquals("setName",inject2.getOperation());
    Assert.assertEquals("doSomething();",inject2.getCode());
    Assert.assertEquals("after",inject3.getType());
    Assert.assertEquals("setAge",inject3.getOperation());
    Assert.assertEquals("doSomething();",inject3.getCode());
    Assert.assertEquals("after",inject4.getType());
    Assert.assertEquals("setSomething",inject4.getOperation());
    Assert.assertEquals("doSomething();",inject4.getCode());
  }

  // Issue#1521
  @Test
  public void toplevelAround() {
    UmpleFile umpleFile = new UmpleFile(pathToInput,"1521_toplevelAround.ump");
    UmpleModel umodel = new UmpleModel(umpleFile);
    Method aMethod ;
    try{
      umodel.run();
      umodel.generate();
    }
    catch (UmpleCompilerException e)
    {
      if(!e.getMessage().contains("1013")) // ignore warning caused by aspect injection.
      {
        throw e;
      }
    }
    finally 
    {  
      UmpleClass uClass = umodel.getUmpleClass(0);
      aMethod = uClass.getMethod(0);
      String methodBodyCode= aMethod.getMethodBody().getCodeblock().getCode();
      String keyWord = "int x";
      String beforeLabelCode = methodBodyCode.substring(0,methodBodyCode.indexOf(keyWord));
      String afterLabelCode = methodBodyCode.substring(methodBodyCode.indexOf(keyWord));
      Assert.assertEquals(true, methodBodyCode.contains(keyWord));
      //before checks: 
      Assert.assertEquals(true, beforeLabelCode.contains("if (true) {"));
      //after checks:
      Assert.assertEquals(true, afterLabelCode.contains("}"));
      Assert.assertEquals(true, afterLabelCode.contains("code after around."));
      Assert.assertEquals(true, afterLabelCode.contains("Label2:"));
      SampleFileWriter.destroy(pathToInput+"/"+"AroundClass.java");
    }
  }

  // Issue 1488
  @Test
  public void multipleConstraintMethodBody() 
  {
    assertNoWarningsParse("1488_multipleConstraintMethodBody.ump");
    // The conditions of the code-less declarations apply to the method
    UmpleClass x = model.getUmpleClass("X");
    Assert.assertEquals(2, x.getMethodPreconditions(methodNamed(x, "m1"), "Java").size());
  }

  // Issue 1488
  @Test
  public void multipleMethodBodyWarning() 
  {
    assertHasWarningsParse("1488_multipleMethodBodyWarning.ump", 49);
  }
  
  // Issue 1519
  @Test
  public void filterWithAttributeInTrait() 
  {
    assertHasNoWarningsParse("1519_filterWithAttributeInTrait.ump");
    Assert.assertEquals(1, model.numberOfUmpleClasses());
  }

  @Test
  public void multiInject()
  {
    assertSimpleParse("680_injectMultipleMethods.ump");

    UmpleClass a = model.getUmpleClass("A");
    Assert.assertEquals(1,a.numberOfCodeInjections());

    CodeInjection aInject = a.getCodeInjection(0);
    Assert.assertEquals("after",aInject.getType());
    Assert.assertEquals("setX,setY", aInject.getOperation());
    Assert.assertEquals("//this code will be injected",aInject.getCode());

    UmpleClass b = model.getUmpleClass("B");
    Assert.assertEquals(1,b.numberOfCodeInjections());

    CodeInjection bInject = b.getCodeInjection(0);
    Assert.assertEquals("before",bInject.getType());
    Assert.assertEquals("setX,setY",bInject.getOperation());
    Assert.assertEquals("//this code will be injected",bInject.getCode());
  }

  @Test
  public void upperCaseAssociationKey()
  {
	assertSimpleParse("284_keyAssociationUpper.ump");

	UmpleClass A = model.getUmpleClass("A");
	Key key = A.getKey();
	Assert.assertEquals(1,key.numberOfMembers());
	Assert.assertEquals("bbbB", key.getMember(0));
  }


  @Test
  public void enumAttributeEmpty()
  {
    assertParse("020_enumEmpty.ump");

    UmpleClass student = model.getUmpleClass("Student");
    Assert.assertEquals(1,student.numberOfStateMachines());
    StateMachine sm = student.getStateMachine(0);
    Assert.assertEquals("Simple",sm.getType());
  }

  @Test
  public void enumShortHandSyntax()
  {
    assertParse("020_enum.ump");
    UmpleClass student = model.getUmpleClass("Student");
    Assert.assertEquals(2,student.numberOfStateMachines());
    StateMachine sm = student.getStateMachine(0);
    Assert.assertEquals("Simple",sm.getType());

    Assert.assertEquals(3,sm.numberOfStates());
    Assert.assertEquals("FullTime", sm.getState(0).getName());
    Assert.assertEquals("PartTime", sm.getState(1).getName());
    Assert.assertEquals("MidTime", sm.getState(2).getName());
  }

  @Test
  public void enumLongHandSyntax()
  {
    assertParse("020_enumLongHand.ump");
    UmpleClass student = model.getUmpleClass("Student");
    Assert.assertEquals(1,student.numberOfStateMachines());
    StateMachine sm = student.getStateMachine(0);
    Assert.assertEquals("Simple",sm.getType());

    Assert.assertEquals(2,sm.numberOfStates());
    Assert.assertEquals("FullTime", sm.getState(0).getName());
    Assert.assertEquals("PartTime", sm.getState(1).getName());
  }

  @Test
  public void nestedUseStatements()
  {
    assertParse("021_nestedUse.ump");

    UmpleClass student = model.getUmpleClass("Student");
    Assert.assertEquals(3,student.numberOfAttributes());
  }

  @Test
  public void immutableOneWayInternalAssociation()
  {
    assertParse("023_immutableInternalAssociation.ump");
    Association as = model.getAssociation(0);
    Assert.assertTrue(as.isImmutable());

    UmpleClass student = model.getUmpleClass("Student");
    AssociationVariable av = student.getAssociationVariable("aMentor");
    Assert.assertTrue(av.isImmutable());
    av = student.getAssociationVariable("them");
    Assert.assertTrue(av.isImmutable());
    av = student.getAssociationVariable("me");
    Assert.assertTrue(av.isImmutable());

    UmpleClass mentor = model.getUmpleClass("Mentor");
    av = mentor.getAssociationVariable("student");
    Assert.assertTrue(av.isImmutable());
  }

  @Test
  public void immutableOtherWayInternalAssociation()
  {
    assertParse("023_immutableInternalOtherWayAssociation.ump");
    Association as = model.getAssociation(0);
    Assert.assertTrue(as.isImmutable());

    UmpleClass student = model.getUmpleClass("Student");
    AssociationVariable av = student.getAssociationVariable("aMentor");
    Assert.assertTrue(av.isImmutable());
    av = student.getAssociationVariable("them");
    Assert.assertTrue(av.isImmutable());
    av = student.getAssociationVariable("me");
    Assert.assertTrue(av.isImmutable());

    UmpleClass mentor = model.getUmpleClass("Mentor");
    av = mentor.getAssociationVariable("student");
    Assert.assertTrue(av.isImmutable());
  }

  @Test
  public void immutableExternalAssociation()
  {
    assertParse("023_immutableExternalAssociation.ump");
    Association as = model.getAssociation(0);
    Assert.assertTrue(as.isImmutable());

    UmpleClass student = model.getUmpleClass("Student");
    AssociationVariable av = student.getAssociationVariable("myMentor");
    Assert.assertTrue(av.isImmutable());
    av = student.getAssociationVariable("them");
    Assert.assertTrue(av.isImmutable());
    av = student.getAssociationVariable("me");
    Assert.assertTrue(av.isImmutable());

    UmpleClass mentor = model.getUmpleClass("Mentor");
    av = mentor.getAssociationVariable("student");
    Assert.assertTrue(av.isImmutable());
  }

  @Test
  public void immutableExternalOtherWayAssociation()
  {
    assertParse("023_immutableExternalOtherWayAssociation.ump");
    Association as = model.getAssociation(0);
    Assert.assertTrue(as.isImmutable());

    UmpleClass student = model.getUmpleClass("Student");
    AssociationVariable av = student.getAssociationVariable("myMentor");
    Assert.assertTrue(av.isImmutable());
    av = student.getAssociationVariable("them");
    Assert.assertTrue(av.isImmutable());
    av = student.getAssociationVariable("me");
    Assert.assertTrue(av.isImmutable());

    UmpleClass mentor = model.getUmpleClass("Mentor");
    av = mentor.getAssociationVariable("student");
    Assert.assertTrue(av.isImmutable());
  }

  @Test
  public void immutableTwoWayAssociationsAreNotAllowed()
  {
    assertFailedParse("023_immutableInternalTwoWayAssociation.ump", new Position("023_immutableInternalTwoWayAssociation.ump",4,2,19), 17);
    assertFailedParse("023_immutableExternalTwoWayAssociation.ump", new Position("023_immutableExternalTwoWayAssociation.ump",10,2,52), 17);
  }

  @Test
  public void immutableAssociationMayNotHaveMutableClassAtDirectedEnd()
  {
    assertFailedParse("023_immutableExternalAssociationInvalid.ump", new Position("023_immutableExternalAssociationInvalid.ump",9,2,51), 13);
    assertFailedParse("023_immutableExternalOtherWayAssociationInvalid.ump", new Position("023_immutableExternalOtherWayAssociationInvalid.ump",9,2,51), 13);
    assertFailedParse("023_immutableExternalReflexiveAssociationInvalid.ump", new Position("023_immutableExternalReflexiveAssociationInvalid.ump",6,2,34), 13);
    assertFailedParse("023_immutableInternalAssociationInvalid.ump", new Position("023_immutableInternalAssociationInvalid.ump",3,2,18), 13);
    assertFailedParse("023_immutableInternalOtherWayAssociationInvalid.ump", new Position("023_immutableInternalOtherWayAssociationInvalid.ump",6,2,35), 13);
    assertFailedParse("023_immutableInternalReflexiveAssociationInvalid.ump", new Position("023_immutableInternalReflexiveAssociationInvalid.ump",3,2,18), 13);
    assertFailedParse("023_immutableInternalReflexiveOtherWayAssociationInvalid.ump", new Position("023_immutableInternalReflexiveOtherWayAssociationInvalid.ump",3,2,18), 13);
  }

  @Test
  public void reflexiveMandatoryAssociationMayNotBeImmutable()
  {
	assertFailedParse("023_immutableReflexiveMandatoryAssociation.ump", 36, 0);
    assertFailedParse("023_immutableReflexiveMandatoryAssociation.ump", new Position("023_immutableReflexiveMandatoryAssociation.ump",8,2,48), 18, 1);
    assertFailedParse("023_immutableReflexiveMandatoryAssociation2.ump", new Position("023_immutableReflexiveMandatoryAssociation2.ump",4,2,31), 18);
    assertFailedParse("023_immutableReflexiveMandatoryOtherWayAssociation.ump", new Position("023_immutableReflexiveMandatoryOtherWayAssociation.ump",8,2,48), 18, 1);
    assertFailedParse("023_immutableReflexiveMandatoryOtherWayAssociation.ump", 36, 0);
    assertFailedParse("023_immutableReflexiveMandatoryOtherWayAssociation2.ump", new Position("023_immutableReflexiveMandatoryOtherWayAssociation2.ump",4,2,31), 18, 1);
    assertFailedParse("023_immutableReflexiveMandatoryOtherWayAssociation2.ump", 36, 0);
  }

  @Test
  public void duplicateAssociationNames()
  {
    assertFailedParse("024_multipleUnnamedAssociationsToSameClass.ump", new Position("024_multipleUnnamedAssociationsToSameClass.ump",5,2,74), 19);
    assertFailedParse("024_multipleAssociationsWithSameName.ump", new Position("024_multipleAssociationsWithSameName.ump",7,2,79), 19);
    assertFailedParse("024_roleNameSameAsClassWithMultiAssocToSameClass.ump", 19);
    assertFailedParse("024_multiAssocToAnotherClassNeedRoleName.ump", 19);
    assertFailedParse("024_multiAssocToAnotherClassCapitalizationRoleName.ump", 19);
    
    List<ErrorMessage> errorMessage = parseErrorMessage("024_multiAssocToSameClassNeedRoleName.ump");
    Assert.assertEquals("There are multiple associations between class 'B' and class 'A'. Unique role names need to be added at 'B' side to distinguish the different association ends in that class.",errorMessage.get(0).getFormattedMessage());
    errorMessage = parseErrorMessage("024_multiAssocToAnotherClassNeedRoleName.ump");
    Assert.assertEquals("There are multiple associations between class 'A' and class 'B'. Unique role names need to be added at 'A' side to distinguish the different association ends in that class.",errorMessage.get(0).getFormattedMessage());
    errorMessage = parseErrorMessage("024_multiAssocToSameClassWithNoRoleName.ump");
    Assert.assertEquals(1, errorMessage.size());
    
    assertParse("024_multipleUnnamedOneWayAssociationsToSameClass.ump");
    assertParse("024_multiAssocToSameClassWithOneRoleName.ump");
    assertParse("024_multiAssocToSameClassWithMultiRoleName.ump");
    assertParse("024_multiAssocToAnotherClassWithOneRuleName.ump");
  }
  
  @Test
  public void duplicateAssociationNamesClassHierarchy()
  {
	  assertFailedParse("024_roleNameSameSubclassSuperclass.ump", 180);
	  assertFailedParse("024_roleNameSameSubclassSuperclass1.ump", 180);
	  assertFailedParse("024_roleNameSameSubclassSuperclass2.ump", 180);
	  assertFailedParse("024_roleNameSameSubclassSuperclass3.ump", 180);
	  assertFailedParse("024_roleNameSameSubclassSuperclass4.ump", 180);
  }

  @Test
  public void duplicateAttributesNames(){
    assertFailedParse("025_multipleAttributesWithSameName.ump", new Position("025_multipleAttributesWithSameName.ump",3,2,16),22);

  }
  @Test @Ignore
  public void whitespaceCharacter()
  {
	  assertSimpleParse("048_codeWithWhitespaceCharacters.ump");
  }

  @Test
  public void commentsBeforeClasses()
  {
    assertParse("400_commentsBeforeClasses.ump");

    UmpleClass student = model.getUmpleClass("Student");
    Assert.assertEquals(1,student.numberOfComments());
    Assert.assertEquals("This is a simple comment",student.getComment(0).getText());
  }

  @Test
  public void test() {
	  assertParse("400_multiCommentsBeforeClassesTest.ump");

	  UmpleClass student = model.getUmpleClass("Student");
	  Assert.assertEquals(2, student.numberOfComments());
	  Assert.assertEquals("This is a simple comment", student.getComment(0).getText());
	  Assert.assertEquals("Multiline comment test", student.getComment(1).getText());
  }

  @Test
  public void commentsBeforeMultipleClasses()
  {
    assertParse("400_commentsBeforeMultipleClasses.ump");

    UmpleClass student = model.getUmpleClass("Student");
    Assert.assertEquals(1,student.numberOfComments());
    Assert.assertEquals("This is a simple comment",student.getComment(0).getText());

    UmpleClass mentor = model.getUmpleClass("Mentor");
    Assert.assertEquals(0,mentor.numberOfComments());

    UmpleClass course = model.getUmpleClass("Course");
    Assert.assertEquals(1,course.numberOfComments());
    Assert.assertEquals("This is a course file",course.getComment(0).getText());
  }

  @Test
  public void commentsWayBeforeClass()
  {
    assertParse("400_commentsWayBeforeClass.ump");
    UmpleClass student = model.getUmpleClass("Student");
    Assert.assertEquals(0,student.numberOfComments());


  }

  @Test
  public void sameLineComments()
  {
    assertSimpleParse("427_CommentPosition.ump");
	// check that attribute comments are attributing properly.
	UmpleClass Test = model.getUmpleClass("Test");
	Attribute a1 = Test.getAttribute("test");
	Assert.assertEquals(2, a1.numberOfComments());
	Attribute a2 = Test.getAttribute("test2");
	Assert.assertEquals(0, a2.numberOfComments());

	// check that association comments are attributing properly.
	UmpleClass X = model.getUmpleClass("X");
	AssociationVariable av1 = X.getAssociationVariable("test");
	Assert.assertEquals(2, av1.numberOfComments());
	AssociationVariable av2 = X.getAssociationVariable("test2");
	Assert.assertEquals(0, av2.numberOfComments());

  }


  @Test
  public void mixingRegularAndDerivedAttributes_bug201()
  {
    //https://code.google.com/p/umple/issues/detail?id=201
    assertParse("030_mixingRegularAndDerivedAttributes_bug201.ump");

    UmpleClass student = model.getUmpleClass("Student");
    Assert.assertEquals(3,student.numberOfAttributes());

  }

  @Test
  public void debugKeyword()
  {
    assertParse("500_DebugMode.ump");
    Assert.assertEquals(true,model.getDebugMode());
  }

  @Test
  public void filenamePropogation()
  {
	assertParse("020_enumLongHand.ump");
	if(parser.getClass() == UmpleInternalParser.class)
       Assert.assertEquals("020_enumLongHand.ump", ((UmpleInternalParser)parser).getFilename());
  }

  @Test
  public void mixin_namespaces(){
	  assertParse("213_mixin_namespaces_1.ump");
	  Assert.assertEquals("A",parser.getModel().getUmpleClass("X").getPackageName());
	  Assert.assertEquals("B",parser.getModel().getUmpleClass("Y").getPackageName());

	  assertParse("213_mixin_namespaces_2.ump");
	  Assert.assertEquals("B",parser.getModel().getUmpleClass("X").getPackageName());
	  Assert.assertEquals("B",parser.getModel().getUmpleClass("Y").getPackageName());

	  assertHasWarningsParse("213_mixin_namespaces_3.ump",30);
	  Assert.assertEquals("A",parser.getModel().getUmpleClass("X").getPackageName());
	  Assert.assertEquals("B",parser.getModel().getUmpleClass("Y").getPackageName());

  }

  // Test for issue #272
  // Author: Blake Quebec Desloges
  @Test
  public void attributeAndAssociationNameClashingBidirectional(){

	  assertFailedParse("024_bidirectional_many_to_one.ump",23);
	  assertFailedParse("024_bidirectional_many_to_some.ump",23);
	  assertFailedParse("024_bidirectional_many_to_many.ump",23);
	  assertFailedParse("024_bidirectional_some_to_one.ump",23);
	  assertFailedParse("024_bidirectional_some_to_some.ump",23);
	  assertFailedParse("024_bidirectional_some_to_many.ump",23);
	  assertFailedParse("024_bidirectional_one_to_one.ump",23);
	  assertFailedParse("024_bidirectional_one_to_some.ump",23);
	  assertFailedParse("024_bidirectional_one_to_many.ump",23);

  }
  @Test
  public void attributeAndAssociationNameClashingUnidirectional(){

	  assertFailedParse("024_unidirectional_many_to_one.ump",23);
	  assertFailedParse("024_unidirectional_many_to_some.ump",23);
	  assertFailedParse("024_unidirectional_many_to_many.ump",23);
	  assertFailedParse("024_unidirectional_some_to_one.ump",36,0);
	  assertFailedParse("024_unidirectional_some_to_one.ump",23,1);
	  assertFailedParse("024_unidirectional_some_to_some.ump",36,0);
	  assertFailedParse("024_unidirectional_some_to_some.ump",23,1);
	  assertFailedParse("024_unidirectional_some_to_many.ump",36,0);
	  assertFailedParse("024_unidirectional_some_to_many.ump",23,1);
	  assertFailedParse("024_unidirectional_one_to_one.ump",36,0);
	  assertFailedParse("024_unidirectional_one_to_one.ump",23,1);
	  assertFailedParse("024_unidirectional_one_to_some.ump",36,0);
	  assertFailedParse("024_unidirectional_one_to_some.ump",23,1);
	  assertFailedParse("024_unidirectional_one_to_many.ump",36,0);
	  assertFailedParse("024_unidirectional_one_to_many.ump",23,1);

  }
  @Test
  public void attributeAndAssociationNameClashingBackwardsUnidirectional(){

	  assertFailedParse("024_back_unidirectional_many_to_one.ump",23);
	  assertFailedParse("024_back_unidirectional_many_to_some.ump",23);
	  assertFailedParse("024_back_unidirectional_many_to_many.ump",23);
	  assertFailedParse("024_back_unidirectional_some_to_one.ump",36,0);
	  assertFailedParse("024_back_unidirectional_some_to_one.ump",23,1);
	  assertFailedParse("024_back_unidirectional_some_to_some.ump",36,0);
	  assertFailedParse("024_back_unidirectional_some_to_some.ump",23,1);
	  assertFailedParse("024_back_unidirectional_some_to_many.ump",36,0);
	  assertFailedParse("024_back_unidirectional_some_to_many.ump",23,1);
	  assertFailedParse("024_back_unidirectional_one_to_one.ump",36,0);
	  assertFailedParse("024_back_unidirectional_one_to_one.ump",23,1);
	  assertFailedParse("024_back_unidirectional_one_to_some.ump",36,0);
	  assertFailedParse("024_back_unidirectional_one_to_some.ump",23,1);
	  assertFailedParse("024_back_unidirectional_one_to_many.ump",36,0);
	  assertFailedParse("024_back_unidirectional_one_to_many.ump",23,1);

  }
  @Test
  public void attributeAndAssociationNameClashingSeparate(){

  	  assertFailedParse("024_separate_back_unidirectional.ump",36,0);
  	assertFailedParse("024_separate_back_unidirectional.ump",23,1);
	  assertFailedParse("024_separate_bidirectional.ump",23);
	  assertFailedParse("024_separate_unidirectional.ump",36,0);
	  assertFailedParse("024_separate_unidirectional.ump",23,1);

  }


  // Test for issue #354
  // Author: Blake Quebec Desloges
  @Test
  public void stateMachineandAttributeNameClashing(){
  	  assertFailedParse("106_invalidNameStateMachineAndAttribute.ump",52);
  }
  @Test
  public void stateMachineandAssociationNameClashing(){
  	  assertFailedParse("106_invalidNameStateMachineAndAssocRoleName1.ump",52);
  	  assertFailedParse("106_invalidNameStateMachineAndAssocRoleName2.ump",52);
  	  assertFailedParse("106_invalidNameStateMachineAndAssocRoleName3.ump",52);
  	  assertFailedParse("106_invalidNameStateMachineAndAssocRoleName4.ump",52);
  }

  @Test
  public void stateMachineConcurrencyBetweenStates()
  {
	  assertFailedParse("103_Concurrent_FirstStateLevel.ump", 53);
  }

  @Test
  public void externalDefinitionAndClassDefinitionCodeGeneration_externalFirst()
  {
    assertParse("026_externalDefinitionAndClassDefinition_first.ump");

    UmpleClass x = model.getUmpleClass("X");
    Assert.assertEquals(1,x.numberOfAttributes());
  }

   @Test
  public void externalDefinitionAndClassDefinitionCodeGeneration_externalMiddle()
  {
    assertParse("026_externalDefinitionAndClassDefinition_middle.ump");

    UmpleClass x = model.getUmpleClass("X");
    Assert.assertEquals(2,x.numberOfAttributes());
  }

  @Test
  public void externalDefinitionAndClassDefinitionCodeGeneration_externalLast()
  {
    assertParse("026_externalDefinitionAndClassDefinition_last.ump");

    UmpleClass x = model.getUmpleClass("X");
    Assert.assertEquals(1,x.numberOfAttributes());
  }

  @Test
  public void generateSuboption()
  {
	  assertParse("027_generateSuboption.ump");
	  Assert.assertEquals("GvClassDiagram", model.getDefaultGenerate());
	  Assert.assertEquals("hideattributes", model.getGenerate(0).getSuboption(0));
	  Assert.assertEquals("showmethods", model.getGenerate(0).getSuboption(1));
  }

  @Test
  public void generateSuboptionOverride()
  {
	  assertParse("027_generateSuboptionOverride.ump");
	  Assert.assertEquals("GvClassDiagram", model.getDefaultGenerate());
	  Assert.assertEquals(true, model.getGenerate(0).getOverride());
	  Assert.assertEquals("blah/blah/blah", model.getDefaultGeneratePath());
	  Assert.assertEquals("hideattributes", model.getGenerate(0).getSuboption(0));
  }
  
  @Test
  public void graphVizLiteralGuards(){
    assertParse("027_generateSuboptionOverride.ump");
  }

  @Test
  public void methodNameConflictUsingDefaulted()
  {
    assertFailedParse("045_javaDefaultedNameConflict.ump", 48);
    assertFailedParse("045_phpDefaultedNameConflict.ump", 48);
    assertFailedParse("045_rubyDefaultedNameConflict.ump", 48);
  }
  
  @Test
  public void autoGeneratedConstructor()
  {
	  assertSimpleParse("003_autogeneratedConstructor.ump");
	  UmpleClass uClass = model.getUmpleClass("X");
	  
	  Method autogeneratedConstructor = new Method("public", "X", "public", false);
	  autogeneratedConstructor.addMethodParameter(new MethodParameter("aStr", "String", "", "", false));
	  autogeneratedConstructor.addMethodParameter(new MethodParameter("aD", "Date", "", "", false));
	  
	  Assert.assertTrue(uClass.hasMethod(autogeneratedConstructor));
  }
  
  @Test
  public void autoGeneratedConstructorRemoveAttribute()
  {
	  assertSimpleParse("003_autogeneratedConstructor.ump");
	  UmpleClass uClass = model.getUmpleClass("X");
	  
	  Method autogeneratedConstructor = new Method("public", "X", "public", false);
	  autogeneratedConstructor.addMethodParameter(new MethodParameter("aStr", "String", "", "", false));
	  autogeneratedConstructor.addMethodParameter(new MethodParameter("aD", "Date", "", "", false));

	  Assert.assertTrue(uClass.hasMethod(autogeneratedConstructor));
	  
	  Attribute att = uClass.getAttribute(2);
	  UmpleClass newClass = new UmpleClass("Test");
	  att.setUmpleClass(newClass);
	  
	  Method autogeneratedConstructorAttRemoved = new Method("public", "X", "public", false);
	  autogeneratedConstructorAttRemoved.addMethodParameter(new MethodParameter("aD", "Date", "", "", false));
	  
	  Assert.assertFalse(uClass.hasMethod(autogeneratedConstructor));
	  Assert.assertTrue(uClass.hasMethod(autogeneratedConstructorAttRemoved));

  }
  
  @Test
  public void autoGeneratedAPIMethods()
  {
	  assertSimpleParse("008_autogeneratedMethodsAttribute.ump");
	  UmpleClass uClass = model.getUmpleClass("X");
	  Assert.assertEquals(uClass.getMethods().size(), 13);
  }
  
  @Test
  public void autoGeneratedGetSetInternalAttribute()
  {
	  assertSimpleParse("008_autogeneratedMethodsInternalAttribute.ump");
	  UmpleClass uClass = model.getUmpleClass("X");
	  
	  // internal attributes should not have a set or get method.
	  Method internalGet = new Method("", "getInternalAttr", "Boolean", false);
	  Method internalSet = new Method("", "setInternalAttr", "Boolean", false);
	  internalSet.addMethodParameter(new MethodParameter("aInternalAttribute", "Boolean", "", "", false));
	  Assert.assertFalse(uClass.hasMethod(internalGet));
	  Assert.assertFalse(uClass.hasMethod(internalSet));
  }
  
  @Test
  public void autoGeneratedGetSetConstAttribute()
  {
	  assertSimpleParse("008_autogeneratedMethodsConstAttribute.ump");
	  UmpleClass uClass = model.getUmpleClass("X");
	  
	  // const attributes should not have a set or get method.
	  Method constGet = new Method("", "getMAX", "Integer", false);
	  Method constSet = new Method("", "setMAX", "Boolean", false);
	  constSet.addMethodParameter(new MethodParameter("aMAX", "Integer", "", "", false));
	  Assert.assertFalse(uClass.hasMethod(constGet));
	  Assert.assertFalse(uClass.hasMethod(constSet));
  }
  
  @Test
  public void autoGeneratedGetSetBasicAttribute()
  {
	  assertSimpleParse("008_autogeneratedMethodsBasicAttribute.ump");
	  UmpleClass uClass = model.getUmpleClass("X");
	  
	  // basic/settable attributes should have both a get and set method.
	  Method settableGet = new Method("", "getD", "Date", false);
	  Method settableSet = new Method("", "setD", "Boolean", false);
	  settableSet.addMethodParameter(new MethodParameter("aD", "Date", "", "", false));
	  Assert.assertTrue(uClass.hasMethod(settableGet));
	  Assert.assertTrue(uClass.hasMethod(settableSet));
  }
  
  @Test
  public void autoGeneratedGetSetImmutableAttribute()
  {
	  assertSimpleParse("008_autogeneratedMethodsImmutableAttribute.ump");
	  UmpleClass uClass = model.getUmpleClass("X");
	  
	  // immutable attributes should only have a get method generated.
	  Method immutableGet = new Method("", "getStr", "String", false);
	  Method immutableSet = new Method("", "setStr", "Boolean", false);
	  Assert.assertTrue(uClass.hasMethod(immutableGet));
	  Assert.assertFalse(uClass.hasMethod(immutableSet));
  }
  
  @Test
  public void autoGeneratedGetSetLazyAttribute()
  {
	  assertSimpleParse("008_autogeneratedMethodsLazyAttribute.ump");
	  UmpleClass uClass = model.getUmpleClass("X");
	  
	  // lazy attributes should have both a set and a get method.
	  Method lazyGet = new Method("", "getLDoub", "Double", false);
	  Method lazySet = new Method("", "setLDoub", "Boolean", false);
	  lazySet.addMethodParameter(new MethodParameter("aLDoub", "Double", "", "", false));
	  Assert.assertTrue(uClass.hasMethod(lazyGet));
	  Assert.assertTrue(uClass.hasMethod(lazySet));
  }
  
  @Test
  public void autoGeneratedGetSetInputAttribute()
  {
	  assertSimpleParse("008_autogeneratedMethodsInputAttribute.ump");
	  UmpleClass uClass = model.getUmpleClass("X");
	  
	  // ivar attributes should have both a set and a get method.
	  Method ivarGet = new Method("", "getIDoub", "Double", false);
	  Method ivarSet = new Method("", "setIDoub", "Boolean", false);
	  ivarSet.addMethodParameter(new MethodParameter("aIDoub", "Double", "", "", false));
	  Assert.assertTrue(uClass.hasMethod(ivarGet));
	  Assert.assertTrue(uClass.hasMethod(ivarSet));
  }
  
  
  @Test
  public void inputModifierCheck()
  {
	  assertSimpleParse("008_autogeneratedMethodsInputAttribute.ump");
	  UmpleClass uClass = model.getUmpleClass("X");
	  
	  //ivar attribute should be qualified as "ivar"
	  Assert.assertEquals(uClass.getAllAttributes().size(), 2);
	  Attribute attr = uClass.getAllAttributes().get(0);
	  Assert.assertTrue( attr.isIsIvar() ); 
	  
	  Attribute nattr = uClass.getAllAttributes().get(1);
	  Assert.assertTrue( !nattr.isIsIvar() ); 
  }
  
  @Test
  public void autoGeneratedGetSetLazyImmutableAttribute()
  {
	  assertSimpleParse("008_autogeneratedMethodsLazyImmutableAttribute.ump");
	  UmpleClass uClass = model.getUmpleClass("X");
	  
	  // lazy immutable attributes should have both a set and a get method.
	  Method lazyImmutableGet = new Method("", "getStr2", "String", false);
	  Method lazyImmutableSet = new Method("", "setStr2", "Boolean", false);
	  lazyImmutableSet.addMethodParameter(new MethodParameter("aStr2", "String", "", "", false));
	  Assert.assertTrue(uClass.hasMethod(lazyImmutableGet));
	  Assert.assertTrue(uClass.hasMethod(lazyImmutableSet));
  }
  
  @Test
  public void autoGeneratedGetSetAutouniqueAttribute()
  {
	  assertSimpleParse("008_autogeneratedMethodsAutouniqueAttribute.ump");
	  UmpleClass uClass = model.getUmpleClass("X");
	  
	  //autounique attributes should have a get method that returns an Integer, and no set method.
	  Method autoUniqueGet = new Method("", "getX", "Integer", false);
	  Method autoUniqueSet = new Method("", "setX", "Boolean", false);
	  autoUniqueSet.addMethodParameter(new MethodParameter("aX", "Integer", "", "", false));
	  Assert.assertTrue(uClass.hasMethod(autoUniqueGet));
	  Assert.assertFalse(uClass.hasMethod(autoUniqueSet));
  }
  
  @Test
  public void autoGeneratedGetSetDefaultedAttribute()
  {
	  assertSimpleParse("008_autogeneratedMethodsDefaultedAttribute.ump");
	  UmpleClass uClass = model.getUmpleClass("X");
	  
	  // defaulted attributes should have a get and set method.
	  Method defaultedGet = new Method("", "getP", "String", false);
	  Method defaultedSet = new Method("", "setP", "Boolean", false);
	  defaultedSet.addMethodParameter(new MethodParameter("aP", "String", "", "", false));
	  Assert.assertTrue(uClass.hasMethod(defaultedGet));
	  Assert.assertTrue(uClass.hasMethod(defaultedSet));
  }

  @Test
  public void removeAllAutogeneratedMethods()
  {
	  assertSimpleParse("008_autogeneratedMethodsAttribute.ump");
	  UmpleClass uClass = model.getUmpleClass("X");
	  Assert.assertEquals(uClass.getMethods().size(), 13);
	  
	  uClass.removeAllAutoGeneratedMethods();
	  Assert.assertEquals(uClass.getMethods().size(), 0);
  }
  
  @Test
  public void removeAutogeneratedMethodsForAttribute()
  {
	  assertSimpleParse("008_autogeneratedMethodsAttributeRemove.ump");
	  UmpleClass uClass = model.getUmpleClass("X");
	  Assert.assertEquals(6, uClass.getMethods().size());
	  
	  uClass.removeAutoGenerateMethodsForAttribute(uClass.getAttribute("x"));
	  Assert.assertEquals(5, uClass.getMethods().size());
	  
	  uClass.removeAutoGenerateMethodsForAttribute(uClass.getAttribute("str"));
	  Assert.assertEquals(3, uClass.getMethods().size());
  }
  
  @Test
  public void queuedMethods()
  {
    assertHasNoWarningsParse("008_queuedMethodDefinition.ump");
    assertFailedParse("008_nonVoidQueuedMethod.ump", 41);
  }

  // Test for issue 412 by F.K
  @Test
  public void commentInAssociation()
  {
	assertParse("412_association_comment.ump");
  }

  // Ensure error 1007 is returned for unrecognized lines
  // Test for issue 516 by M.K
  @Test
  public void assertSetFailedPosition() throws Exception {
    assertHasWarningsParse("380_noLineEndingClass.ump",1007);
    assertHasWarningsParse("380_noLineEndingTrait.ump",1007);
    assertHasWarningsParse("380_multipleNoLineEndingsClass.ump",1007);
    assertHasWarningsParse("380_multipleNoLineEndingsTrait.ump",1007);
  }
  
  // Issue 1008
  @Test
  public void parseUmpleEnumerationDefinedInClass() {
    assertSimpleParse("050_enumerationDefinedInClass.ump");
    UmpleClass uClass = model.getUmpleClass("Student");
    Assert.assertEquals(3, uClass.getEnums().size());

    Assert.assertEquals("status", uClass.getEnum(0).getName());
    Assert.assertEquals("FullTime", uClass.getEnum(0).getEnumValue(0));
    Assert.assertEquals("PartTime", uClass.getEnum(0).getEnumValue(1));

    Assert.assertEquals("grade", uClass.getEnum(1).getName());
    Assert.assertEquals("High", uClass.getEnum(1).getEnumValue(0));

    Assert.assertEquals("relationshipStatus", uClass.getEnum(2).getName());
    Assert.assertEquals("single", uClass.getEnum(2).getEnumValue(0));
    Assert.assertEquals("married", uClass.getEnum(2).getEnumValue(1));
    Assert.assertEquals("divorced", uClass.getEnum(2).getEnumValue(2));
  }
  
  // Issue 1008
  @Test
  public void parseUmpleEnumerationDefinedAtTopLevel() {
    assertSimpleParse("050_enumerationDefinedAtTopLevel.ump");
    UmpleClass c1 = model.getUmpleClass("C1");
    UmpleClass c2 = model.getUmpleClass("C2");
    Assert.assertEquals(1, model.getEnums().size());
    Assert.assertEquals(0, c1.getEnums().size());
    Assert.assertEquals(0, c2.getEnums().size());
    Assert.assertEquals("Status", model.getEnum(0).getName());
    Assert.assertEquals("married", model.getEnum(0).getEnumValue(0));
    Assert.assertEquals("single", model.getEnum(0).getEnumValue(1));
    Assert.assertEquals("divorced", model.getEnum(0).getEnumValue(2));
  }
  
//Issue 1008
 @Test
 public void parseUmpleEnumerationDefinedAtTopLevelAndInClass() {
   assertSimpleParse("050_enumerationDefinedAtTopLevelAndInClass.ump");
   UmpleClass c1 = model.getUmpleClass("C1");
   UmpleClass c2 = model.getUmpleClass("C2");
   Assert.assertEquals(1, model.getEnums().size());
   Assert.assertEquals(0, c1.getEnums().size());
   Assert.assertEquals(1, c2.getEnums().size());
   Assert.assertEquals("Status", model.getEnum(0).getName());
   Assert.assertEquals("married", model.getEnum(0).getEnumValue(0));
   Assert.assertEquals("single", model.getEnum(0).getEnumValue(1));
   Assert.assertEquals("divorced", model.getEnum(0).getEnumValue(2));
   Assert.assertEquals("Gender", c2.getEnum(0).getName());
   Assert.assertEquals("male", c2.getEnum(0).getEnumValue(0));
   Assert.assertEquals("female", c2.getEnum(0).getEnumValue(1));
 }
 
 // Issue 1008
 @Test
 public void duplicateEnumerationsError() {
   assertFailedParse("050_duplicateEnumerationsError.ump", 95);
 }
 
 //Issue 1008
 @Test
 public void duplicateEnumsInClass() {
  assertFailedParse("050_duplicateEnumsInClass.ump", 95);
 }

 //Issue 1522
 @Test
 public void parseUmpleEnumerationDefinedInAssociationClass () {
    assertSimpleParse("050_enumerationDefinedInAssociationClass.ump");
    UmpleClass uClass = model.getUmpleClass("C");
    Assert.assertEquals(1, uClass.getEnums().size());

    Assert.assertEquals("AttributeName", uClass.getEnum(0).getName());
    Assert.assertEquals("something", uClass.getEnum(0).getEnumValue(0));
 }

 //Issue 1662
 @Test
 public void rolenameMatchingClassnameWarning() {
    assertHasWarningsParse("089_rolenameMatchingClassname1.ump", 89);
    assertHasWarningsParse("089_rolenameMatchingClassname2.ump", 89);
    assertHasNoWarningsParse("089_rolenameMatchingClassname3.ump");
    assertHasWarningsParse("089_rolenameMatchingClassname4.ump", 89);
 }

 //Issue 2220
 @Test
 public void associationSpecializationMultiplicityError() {
    assertFailedParse("181_associationSpecializationMultiplicity1.ump", 181);
    assertFailedParse("181_associationSpecializationMultiplicity2.ump", 181);
    assertSimpleParse("181_associationSpecializationMultiplicityFix.ump");
 }

 // Issue 1008
 @Test
 public void namingConflictBetweenEnumerationAndClass() {
   assertFailedParse("051_namingConflictBetweenEnumerationAndClass1.ump", 96);
   assertFailedParse("051_namingConflictBetweenEnumerationAndClass2.ump", 96);
   assertFailedParse("051_namingConflictBetweenEnumerationAndClass3.ump", 96);
 }
 
 // Issue 1008
 @Test
 public void namingConflictBetweenEnumerationAndInterface() {
   assertFailedParse("051_namingConflictBetweenEnumerationAndInterface1.ump", 96);
 }
 
 // Issue 1008
 @Test
 public void namingConflictBetweenEnumerationAndTrait() {
   assertFailedParse("051_namingConflictBetweenEnumerationAndTrait1.ump", 96);
 }
 
 // Issue 1008
 @Test
 public void enumerationConflictsWithStateMachine() {
   assertFailedParse("052_enumerationConflictsWithStateMachine1.ump", 97);
   assertFailedParse("052_enumerationConflictsWithStateMachine2.ump", 97);
 }
 
 // Issue 1008
 @Test
 public void methodParameterAmbiguityCausedByEnumeration() {
   assertHasNoWarningsParse("054_methodParameterAmbiguityCausedByEnumeration1.ump");
   assertHasWarningsParse("054_methodParameterAmbiguityCausedByEnumeration2.ump", 102);
   assertHasNoWarningsParse("054_methodParameterAmbiguityCausedByEnumeration3.ump");
 }
 
 // Issue 1008
 @Test
 public void eventParameterAmbiguityCausedByEnumeration() {
   assertHasWarningsParse("055_eventParameterAmbiguityCausedByEnumeration1.ump", 103);
   assertHasNoWarningsParse("055_eventParameterAmbiguityCausedByEnumeration2.ump");
   assertHasNoWarningsParse("055_eventParameterAmbiguityCausedByEnumeration3.ump");
 }
 
 //Issue 1008
 @Test
 public void enumerationInBidirectionalAssoc() {
  assertFailedParse("056_enumerationInBidirectionalAssoc1.ump", 104);
  assertHasNoWarningsParse("056_enumerationInBidirectionalAssoc2.ump");
 }
 
 //Issue 1008
 @Test
 public void enumerationInComposition() {
  assertFailedParse("057_enumerationInComposition1.ump", 105);
  assertFailedParse("057_enumerationInComposition2.ump", 105);
  assertHasNoWarningsParse("057_enumerationInComposition3.ump");
 }

 //Issue 1008
 @Test
 public void enumerationInUnidirectionalAssoc() {
  assertHasWarningsParse("058_enumerationInUnidirectionalAssoc1.ump", 106);
  assertHasWarningsParse("058_enumerationInUnidirectionalAssoc2.ump", 106);
  assertHasNoWarningsParse("058_enumerationInUnidirectionalAssoc3.ump");
 }

  //Issue 211
  @Test
  public void typeIsAccessSpecifier() {
    assertHasWarningsParse("142_typeIsAccessSpecifierPublic.ump", 142);
    assertHasWarningsParse("142_typeIsAccessSpecifierProtected.ump", 142);
    assertHasWarningsParse("142_typeIsAccessSpecifierPrivate.ump", 142);
  }
  
  @Test
  public void multivaluedAttributeAssignment()
  {
    assertFailedParse("008_multivaluedAttributeAssignment1.ump", 81);
    assertFailedParse("008_multivaluedAttributeAssignment2.ump", 81);
  }
  
  
  
  // Issue 1376
  @Test
  public void multivaluedAttributeInitialization()
  {	 
	assertFailedParse("008_multivaluedAttributeInitialization.ump", 83);//Derived variable should not contain list indicator   
  }

  //Issue 1277
  @Test
  public void templateInexistentReference()
  {
    assertFailedParse("028_templateInexistentReference.ump",3504);
    assertFailedParse("028_multipleTemplateInexistentReferences.ump",3504);
  }
  
  //Issue 460
  @Test
  public void nestedGenericTypes()
  {
    assertHasWarningsParse("424_nestedGenerics1.ump", 46);
    assertHasWarningsParse("424_nestedGenerics2.ump", 1007);
  }

  //Issue 546
  @Test
  public void portPrefixAttributeNameAssignment()
  {
    assertHasNoWarningsParse("701_validAttributeName.ump");
  }
 
  //Issue 1351
  @Test
  public void conflictingModifiersForStateDependentMethods() {
    assertHasWarningsParse("106_conflictingMethodModifiers.ump", 82);
  }

  //Issue 775
  @Test
  public void validCodeInjection() {
    assertHasNoWarningsParse("702_validCodeInjection.ump");
  }

  //Issue 2278
  @Test
  public void portNameInvalid()
  {
    assertFailedParse("2278_portNameInvalid.ump", 3601);
  }

  //Issue 2278
  @Test
  public void portBindingComponentCannotBeResolved()
  {
    assertFailedParse("2278_portBindingFromComponentUnresolved.ump", 3603);
    assertFailedParse("2278_portBindingToComponentUnresolved.ump", 3604);
  }

  //Issue 2278
  @Test
  public void portNameCannotBeResolved()
  {
    assertFailedParse("2278_portNameCannotBeResolved.ump", 3607);
    assertFailedParse("2278_noDestinationClassName.ump", 3607);
  }

  //Issue 2278
  @Test
  public void defaultedAttributeMissingDefault()
  {
    assertFailedParse("2278_defaultedAttributeMissingDefault.ump", 6);
  }

  //Issue 2278
  @Test
  public void keyAlreadySpecified()
  {
    assertHasWarningsParse("2278_keyAlreadySpecified.ump", 7);
  }

  //Issue 2278
  @Test
  public void associationClassMissingEnd()
  {
    assertFailedParse("2278_associationClassMissingEnd.ump", 8);
  }

  //Issue 2278
  @Test
  public void reflexiveAssociationLowerBound()
  {
    assertFailedParse("2278_reflexiveLowerBound.ump", 9);
  }

  //Issue 2278
  @Test
  public void singletonMultiplicityOverOne()
  {
    assertHasWarningsParse("2278_singletonMultiplicityOverOne.ump", 10);
  }

  //Issue 2278
  @Test
  public void sortKeyNotOfUmpleType()
  {
    assertFailedParse("2278_sortKeyNotUmpleType.ump", 24);
  }

  //Issue 2278
  @Test
  public void sortKeyNotFound()
  {
    assertFailedParse("2278_sortKeyNotFound.ump", 25);
  }

  //Issue 2278
  @Test
  public void emptyKeyStatement()
  {
    assertHasWarningsParse("2278_emptyKeyStatement.ump", 47);
  }

  //Issue 2278
  @Test
  public void singletonAssociationMultiplicityOne()
  {
    assertHasWarningsParse("2278_singletonAssociationMultiplicityOne.ump", 2);
  }

  //Issue 2278
  @Test
  public void stateMachineCannotBeNamedTimer()
  {
    assertFailedParse("2278_stateMachineNamedTimer.ump", 75);
  }

  //Issue 2278
  @Test
  public void constantNameInvalid()
  {
    assertFailedParse("2278_constantNameInvalid.ump", 160);
  }

  //Issue 2278
  @Test
  public void constantNameNotUpperCase()
  {
    assertHasWarningsParse("2278_constantNameNotUpperCase.ump", 161);
  }

  //Issue 2278
  @Test
  public void customConstructorDiscouraged()
  {
    assertHasWarningsParse("2278_customConstructor.ump", 170);
  }

  //Issue 2278
  @Test
  public void traitNameNotCapitalized()
  {
    assertHasWarningsParse("2278_traitNameNotCapitalized.ump", 201);
  }

  //Issue 2278
  @Test
  public void traitNotAvailable()
  {
    assertFailedParse("2278_traitNotAvailable.ump", 202);
  }

  //Issue 2278
  @Test
  public void standaloneStateMachineMethod()
  {
    assertHasWarningsParse("2278_standaloneStateMachineMethod.ump", 1015);
  }

  //Issue 2278
  @Test
  public void methodSyntaxNotParsed()
  {
    assertHasWarningsParse("2278_methodSyntaxNotParsed.ump", 1008);
  }

  //Issue 2278
  @Test
  public void constraintSyntaxNotParsed()
  {
    assertHasWarningsParse("2278_constraintSyntaxNotParsed.ump", 1010);
    // The fixture has a single malformed constraint, so 1010 is the only message
    Assert.assertEquals(1, parser.getParseResult().numberOfErrorMessages());
  }

  //Issue 2278
  @Test
  public void emitMethodCannotBeMain()
  {
    assertFailedParse("2278_emitMethodCannotBeMain.ump", 3501);
  }

  //Issue 2278
  @Test
  public void fixmlTagNotClosedCorrectly()
  {
    assertFailedParse("2278_fixmlTagNotClosed.ump", 4500);
  }

  //Issue 2278
  @Test
  public void interfaceTestNotImplemented()
  {
    assertHasWarningsParse("2278_interfaceTestNotImplemented.ump", 6001);
  }

  //Issue 2278
  @Test
  public void distributedAssociationToNonDistributedClass()
  {
    assertHasWarningsParse("2278_distributedAssociationToNonDistributed.ump", 7002);
  }

  @Test
  public void testSemicolonUnicode()
  {
    UmpleFile uFile = new UmpleFile(pathToInput,"classAttributeContainsSemicolons.ump");
    UmpleModel umodel = new UmpleModel(uFile);
    umodel.run();
    String attributeValue = umodel.getUmpleClass(0).getAttribute(0).getValue().trim();
    Assert.assertTrue(attributeValue.equals("\"int x =10 ; x++ ;\""));	
    SampleFileWriter.destroy(pathToInput+"/"+"AttriWithSemicolons.java");
  }
  public boolean parse(String filename)
  {
    //String input = SampleFileWriter.readContent(new File(pathToInput, filename));
    File file = new File(pathToInput,filename);
    ErrorTypeSingleton.getInstance().reset();
    model = new UmpleModel(new UmpleFile(pathToInput,filename));
    model.setShouldGenerate(false);
    RuleBasedParser rbp = new RuleBasedParser();
    parser = new UmpleInternalParser(umpleParserName,model,rbp);
    ParseResult result = rbp.parse(file);
    model.extractAnalyzersFromParser(rbp);
    model.setLastResult(result);
    System.out.println(rbp.getRootToken());
    boolean answer = result.getWasSuccess();
    if (answer)
    {
      answer = parser.analyze(false).getWasSuccess();
    }
    return answer;
  }

  public boolean parseWarnings(String filename)
  {
    ErrorTypeSingleton.getInstance().reset();
    File file = new File(pathToInput,filename);
    model = new UmpleModel(new UmpleFile(pathToInput,filename));
    model.setShouldGenerate(false);
    RuleBasedParser rbp = new RuleBasedParser();
    parser = new UmpleInternalParser(umpleParserName,model,rbp);
    ParseResult result = rbp.parse(file);
    model.extractAnalyzersFromParser(rbp);
    model.setLastResult(result);
    boolean answer = result.getWasSuccess();
    if (answer)
    {
      answer = parser.analyze(false).getWasSuccess();
    }
    return answer;
  }
  
  public List<ErrorMessage> parseErrorMessage(String filename)
  {
    //String input = SampleFileWriter.readContent(new File(pathToInput, filename));
    File file = new File(pathToInput,filename);
    ErrorTypeSingleton.getInstance().reset();
    model = new UmpleModel(new UmpleFile(pathToInput,filename));
    model.setShouldGenerate(false);
    RuleBasedParser rbp = new RuleBasedParser();
    parser = new UmpleInternalParser(umpleParserName,model,rbp);
    ParseResult result = rbp.parse(file);
    model.extractAnalyzersFromParser(rbp);
    model.setLastResult(result);
    System.out.println(rbp.getRootToken());
    boolean answer = result.getWasSuccess();
    if (answer)
    {
      answer = parser.analyze(false).getWasSuccess();
    }
    return result.getErrorMessages();
  }

  // Assertion case where we expect the parse to succeed - may be overridden
  public void assertParse(String filename)
  {
    Assert.assertEquals(true,parse(filename));
  }

  // Assertion case where we expect the parse to succeed
  public void assertSimpleParse(String filename)
  {
    Assert.assertEquals(true,parse(filename));
  }

  // Assertion for case where we expect parse to fail, and care about the position
  public void assertFailedParse(String filename, Position expectedPosition)
  {
    boolean answer = parse(filename);
    Assert.assertEquals(false, answer);
    if (model.getLastResult().numberOfErrorMessages() != 0)
    {
      Assert.assertEquals(expectedPosition, model.getLastResult().getErrorMessage(0).getPosition());
    }
    else
    {
      Assert.fail("There were no error messages. Was looking at" + expectedPosition + ".");
    }
  }

  // Assertion for case where we expect parse to fail and care about the position and the error
  public void assertFailedParse(String filename, Position expectedPosition, int expectedError)
  {
    assertFailedParse(filename, expectedPosition);
    if (parser.getParseResult().numberOfErrorMessages() != 0)
    {
      Assert.assertEquals(expectedError, parser.getParseResult().getErrorMessage(0).getErrorType().getErrorCode());
    }
    else
    {
      Assert.fail("There were no error messages. Was looking for " + expectedError + "at" + expectedPosition + ".");
    }
  }

  // Assertion for case where we expect parse to fail and care about the position, the error and the error Index per issue347
  public void assertFailedParse(String filename, Position expectedPosition, int expectedError, int expectedErrorIndex)
  {
    assertFailedParse(filename, expectedPosition);
    if (parser.getParseResult().numberOfErrorMessages() != 0)
    {
      Assert.assertEquals(expectedError, parser.getParseResult().getErrorMessage(expectedErrorIndex).getErrorType().getErrorCode());
    }
    else
    {
      Assert.fail("There were no error messages. Was looking for " + expectedError + "at" + expectedErrorIndex + ".");
    }
  }

  // Assertion for case where we expect parse to fail care about the error number but not the position
  public void assertFailedParse(String filename, int expectedError)
  {
    boolean answer = parse(filename);
    Assert.assertEquals(false, answer);
    if (model.getLastResult().numberOfErrorMessages() != 0)
    {
      Assert.assertEquals(expectedError, model.getLastResult().getErrorMessage(0).getErrorType().getErrorCode());
    }
    else
    {
      Assert.fail("There were no error messages. Was looking for " + expectedError + ".");
    }
  }

  // Assertion case where we expect warnings at certain positions but don't care about the warning number
  public void assertHasWarningsParse(String filename, Position expectedPosition)
  {
    boolean answer = parseWarnings(filename);
    Assert.assertEquals(true, answer);
    if (parser.getParseResult().getHasWarnings())
    {
      Position actualPosition = parser.getParseResult().getPosition();
      if (!expectedPosition.equals(actualPosition))
      {
        Assert.fail("Did not fail at " + expectedPosition + " (" + expectedPosition.getOffset() + ")" + " but instead at " + actualPosition + " (" + actualPosition.getOffset() + ")");
      }
    }
    else
    {
      Assert.fail("There were no error messages. Was looking at " + expectedPosition + ".");
    }
  }

  // Assertion for case where we expect parse to fail and care about the error number and error index per issue347
  public void assertFailedParse(String filename, int expectedError, int expectedErrorIndex)
  {
    boolean answer = parse(filename);
    Assert.assertEquals(false, answer);
    if (model.getLastResult().numberOfErrorMessages() != 0)
    {
      Assert.assertEquals(expectedError, model.getLastResult().getErrorMessage(expectedErrorIndex).getErrorType().getErrorCode());
    }
    else
    {
      Assert.fail("There were no error messages. Was looking for " + expectedError + "at" + expectedErrorIndex + ".");
    }
  }

  // Assertion case where we expect warnings and care about the position and the warning number
  public void assertHasWarningsParse(String filename, Position expectedPosition, int expectedError)
  {
    assertHasWarningsParse(filename, expectedPosition);
    if (parser.getParseResult().getHasWarnings())
    {
      Assert.assertEquals(expectedError, parser.getParseResult().getErrorMessage(0).getErrorType().getErrorCode());
    }
    else
    {
      Assert.fail("There were no warnings. Was looking for " + expectedError + "at" + expectedPosition + ".");
    }
  }

  // Assertion case where we expect warnings and care about the  warning number but not the position
  public void assertHasNoWarningsParse(String filename)
  {
    boolean answer = parseWarnings(filename);
    Assert.assertEquals(true, answer);
    if (parser.getParseResult().numberOfErrorMessages() > 0)
    {
      Assert.fail("Expected no warnings, but found " + parser.getParseResult().numberOfErrorMessages() + " warnings.");
    }
  }


  // Assertion case where we expect warnings and care about the  warning number but not the position
  public void assertHasWarningsParse(String filename, int expectedError)
  {
    boolean answer = parseWarnings(filename);
    Assert.assertEquals(true, answer);
    if (parser.getParseResult().getHasWarnings())
    {
      Assert.assertEquals(expectedError, parser.getParseResult().getErrorMessage(0).getErrorType().getErrorCode());
    }
    else
    {
      Assert.fail("There were no warnings. Was looking for " + expectedError + ".");
    }
  }

  //Assertion case where we expect warnings and care about the  warning number but not the position
  public void assertHasWarningsParse(String filename, int expectedError, int expectedErrorIndex)
  {
    boolean answer = parseWarnings(filename);
    Assert.assertEquals(true, answer);
    if (parser.getParseResult().getHasWarnings())
    {
      Assert.assertEquals(expectedError, parser.getParseResult().getErrorMessage(expectedErrorIndex).getErrorType().getErrorCode());
    }
    else
    {
      Assert.fail("There were no warnings. Was looking for " + expectedError + " at " + expectedErrorIndex + ".");
    }
  }

  //Assertion case where we expect no warnings generated
  public void assertNoWarningsParse(String filename)
  {
	boolean answer = parseWarnings(filename);
	Assert.assertEquals(true, answer);
	Assert.assertEquals(true, parser.getParseResult().getErrorMessages().isEmpty());
  }
}
