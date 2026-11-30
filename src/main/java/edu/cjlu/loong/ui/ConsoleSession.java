package edu.cjlu.loong.ui;
import java.io.*;
import java.math.BigDecimal;
import java.util.Scanner;
/** Owns the input stream and global q/b conventions for every workspace. */
public final class ConsoleSession {
    private final Scanner input;
    private final PrintWriter out;
    static final class Exit extends RuntimeException { }
    static final class Back extends RuntimeException { }
    public ConsoleSession(Reader input, Writer output) {
        this.input = new Scanner(input); this.out = new PrintWriter(output, true);
    }
    public PrintWriter out() { return out; }
    public String ask(String prompt) {
        out.print(prompt + " > "); out.flush();
        if (!input.hasNextLine()) throw new Exit();
        String value = input.nextLine().strip();
        if (value.equalsIgnoreCase("q")) throw new Exit();
        if (value.equalsIgnoreCase("b")) throw new Back();
        return value;
    }
    public int number(String prompt) {
        try { return Integer.parseInt(ask(prompt)); }
        catch (NumberFormatException ex) { throw new IllegalArgumentException("Enter a whole number."); }
    }
    public BigDecimal money(String prompt) {
        try { return new BigDecimal(ask(prompt)); }
        catch (NumberFormatException ex) { throw new IllegalArgumentException("Enter a valid price, for example 18.50."); }
    }
    /** b at a workspace menu returns home; b inside an action cancels that action. */
    public String action(String prompt) {
        try { return ask(prompt); }
        catch (Back e) { return "0"; }
    }
}
