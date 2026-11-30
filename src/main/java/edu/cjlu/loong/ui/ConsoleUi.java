package edu.cjlu.loong.ui;
import edu.cjlu.loong.service.OrderQueries;
import java.io.*;
import java.util.List;
/** Main-menu navigation only; registered workspaces supply their own interactions. */
public final class ConsoleUi {
    private final List<Workspace> workspaces;
    private final OrderQueries orders;
    private final ConsoleSession session;
    private final RestaurantView view;
    private Workspace current;
    public ConsoleUi(List<Workspace> workspaces, OrderQueries orders, ConsoleSession session) {
        this.workspaces = List.copyOf(workspaces); this.orders = orders; this.session = session;
        view = new RestaurantView(session);
    }
    public void run() {
        PrintWriter out = session.out();
        out.println("WELCOME TO LOONG RESTAURANT\nEnglish CUI | CNY | Tables 1-20 | q: exit | b: cancel current input\nEvery successful change is saved automatically. Use one running instance per data file.");
        try {
            while (true) {
                try {
                    if (current != null) {
                        if (!current.show()) current = null;
                    } else {
                        out.println("\n=== MAIN MENU ===");
                        for (int i = 0; i < workspaces.size(); i++) out.println((i + 1) + " " + workspaces.get(i).label());
                        out.println((workspaces.size() + 1) + " View all orders\n0 Exit");
                        String choice = session.ask("Select");
                        if (choice.equals("0")) throw new ConsoleSession.Exit();
                        if (choice.equals(Integer.toString(workspaces.size() + 1))) view.showOrders(orders.orders());
                        else {
                            int selected;
                            try { selected = Integer.parseInt(choice); }
                            catch (NumberFormatException e) { out.println("Select an option from the menu."); continue; }
                            if (selected >= 1 && selected <= workspaces.size()) current = workspaces.get(selected - 1);
                            else out.println("Select an option from the menu.");
                        }
                    }
                } catch (ConsoleSession.Back e) { out.println("Input cancelled."); }
                  catch (IllegalArgumentException | ArithmeticException e) { out.println("Cannot complete: " + e.getMessage()); }
                  catch (IOException e) { out.println("Save failed; change was not applied: " + e.getMessage()); }
            }
        } catch (ConsoleSession.Exit e) { out.println("Goodbye. Previously completed changes are saved."); }
    }
}
