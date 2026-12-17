import java.io.*;
import java.util.*;

public class StockTradingPlatform {

    static class Stock {
        private final String symbol;
        private final String name;
        private double price;
        private double previousPrice;

        public Stock(String symbol, String name, double initialPrice) {
            this.symbol = symbol.toUpperCase();
            this.name = name;
            this.price = initialPrice;
            this.previousPrice = initialPrice;
        }

        public String getSymbol() {
            return symbol;
        }

        public String getName() {
            return name;
        }

        public double getPrice() {
            return price;
        }

        public double getPreviousPrice() {
            return previousPrice;
        }

        public void setPrice(double price) {
            this.price = price;
        }

        public void setPreviousPrice(double previousPrice) {
            this.previousPrice = previousPrice;
        }

        public double getChangePercent() {
            if (previousPrice == 0) return 0.0;
            return ((price - previousPrice) / previousPrice) * 100.0;
        }

        public void simulateNextDay(Random random) {
            previousPrice = price;
            double deltaPercent = (random.nextDouble() * 10.0) - 5.0; // -5% to +5%
            double updated = price * (1.0 + (deltaPercent / 100.0));
            price = Math.max(1.0, Math.round(updated * 100.0) / 100.0);
        }
    }

    static class Transaction {
        private final String type;
        private final String symbol;
        private final int quantity;
        private final double price;
        private final int day;

        public Transaction(String type, String symbol, int quantity, double price, int day) {
            this.type = type;
            this.symbol = symbol;
            this.quantity = quantity;
            this.price = price;
            this.day = day;
        }

        public String toFileLine() {
            return type + "," + symbol + "," + quantity + "," + price + "," + day;
        }

        public static Transaction fromFileLine(String line) {
            String[] p = line.split(",");
            if (p.length != 5) return null;
            return new Transaction(p[0], p[1], Integer.parseInt(p[2]), Double.parseDouble(p[3]), Integer.parseInt(p[4]));
        }

        @Override
        public String toString() {
            return String.format("Day %-3d | %-4s | %-6s | Qty: %-4d | Price: $%.2f | Total: $%.2f",
                    day, type, symbol, quantity, price, quantity * price);
        }
    }

    static class PortfolioPoint {
        private final int day;
        private final double portfolioValue;
        private final double depositedCash;

        public PortfolioPoint(int day, double portfolioValue, double depositedCash) {
            this.day = day;
            this.portfolioValue = portfolioValue;
            this.depositedCash = depositedCash;
        }

        public String toFileLine() {
            return day + "," + portfolioValue + "," + depositedCash;
        }

        public static PortfolioPoint fromFileLine(String line) {
            String[] p = line.split(",");
            if (p.length != 3) return null;
            return new PortfolioPoint(Integer.parseInt(p[0]), Double.parseDouble(p[1]), Double.parseDouble(p[2]));
        }

        @Override
        public String toString() {
            double returnPct = depositedCash > 0 ? ((portfolioValue - depositedCash) / depositedCash) * 100.0 : 0.0;
            String sign = returnPct >= 0 ? "+" : "";
            return String.format("Day %-3d | Value: $%9.2f | Deposited: $%9.2f | Return: %s%.2f%%",
                    day, portfolioValue, depositedCash, sign, returnPct);
        }
    }

    private static final String SAVE_FILE = "portfolio.txt";
    private final Map<String, Stock> market = new LinkedHashMap<>();
    private final Map<String, Integer> holdings = new LinkedHashMap<>();
    private final Map<String, Double> costBasis = new LinkedHashMap<>();
    private final List<Transaction> transactions = new ArrayList<>();
    private final List<PortfolioPoint> history = new ArrayList<>();
    private final Random random = new Random();

    private int day = 0;
    private double cash = 10000.0;
    private double totalDeposited = 10000.0;

    public StockTradingPlatform() {
        initializeMarket();
        loadFromFile();
        if (history.isEmpty()) {
            recordHistory();
        }
    }

    private void initializeMarket() {
        market.put("AAPL", new Stock("AAPL", "Apple Inc.", 185.00));
        market.put("GOOG", new Stock("GOOG", "Alphabet Inc.", 170.00));
        market.put("MSFT", new Stock("MSFT", "Microsoft Corp.", 370.00));
        market.put("TSLA", new Stock("TSLA", "Tesla Inc.", 240.00));
        market.put("AMZN", new Stock("AMZN", "Amazon.com Inc.", 190.00));
    }

    public void displayMarket() {
        System.out.println("\n--- Market Data (Day " + day + ") ---");
        System.out.printf("%-8s %-20s %-10s %-10s%n", "Symbol", "Company", "Price ($)", "Change");
        for (Stock s : market.values()) {
            double chg = s.getChangePercent();
            String sign = chg >= 0 ? "+" : "";
            System.out.printf("%-8s %-20s $%-9.2f %s%.2f%%%n",
                    s.getSymbol(), s.getName(), s.getPrice(), sign, chg);
        }
    }

    public void buyStock(Scanner sc) {
        displayMarket();
        System.out.print("Enter stock symbol to buy: ");
        String symbol = sc.nextLine().trim().toUpperCase();
        Stock stock = market.get(symbol);
        if (stock == null) {
            System.out.println("Invalid stock symbol.");
            return;
        }

        int qty = readPositiveInt(sc, "Enter quantity to buy: ");
        if (qty <= 0) return;

        double totalCost = qty * stock.getPrice();
        if (totalCost > cash) {
            System.out.printf("Insufficient funds. Required: $%.2f, Available cash: $%.2f%n", totalCost, cash);
            return;
        }

        cash -= totalCost;
        holdings.put(symbol, holdings.getOrDefault(symbol, 0) + qty);
        costBasis.put(symbol, costBasis.getOrDefault(symbol, 0.0) + totalCost);
        transactions.add(new Transaction("BUY", symbol, qty, stock.getPrice(), day));
        recordHistory();

        System.out.printf("Bought %d shares of %s at $%.2f each (Total: $%.2f).%n",
                qty, symbol, stock.getPrice(), totalCost);
    }

    public void sellStock(Scanner sc) {
        if (holdings.isEmpty()) {
            System.out.println("You do not own any shares to sell.");
            return;
        }

        System.out.print("Enter stock symbol to sell: ");
        String symbol = sc.nextLine().trim().toUpperCase();
        int owned = holdings.getOrDefault(symbol, 0);
        if (owned <= 0) {
            System.out.println("You do not own shares of " + symbol + ".");
            return;
        }

        int qty = readPositiveInt(sc, "Enter quantity to sell (Owned: " + owned + "): ");
        if (qty <= 0) return;
        if (qty > owned) {
            System.out.println("Cannot sell more shares than owned (" + owned + ").");
            return;
        }

        Stock stock = market.get(symbol);
        double price = stock != null ? stock.getPrice() : 0.0;
        double proceeds = qty * price;
        double currentCost = costBasis.getOrDefault(symbol, 0.0);
        double costReduction = currentCost * ((double) qty / owned);

        cash += proceeds;
        int remaining = owned - qty;
        if (remaining == 0) {
            holdings.remove(symbol);
            costBasis.remove(symbol);
        } else {
            holdings.put(symbol, remaining);
            costBasis.put(symbol, Math.max(0.0, currentCost - costReduction));
        }

        transactions.add(new Transaction("SELL", symbol, qty, price, day));
        recordHistory();

        System.out.printf("Sold %d shares of %s at $%.2f each (Total: $%.2f).%n", qty, symbol, price, proceeds);
    }

    public void displayPortfolio() {
        System.out.println("\n--- Portfolio Summary (Day " + day + ") ---");
        System.out.printf("Cash Balance   : $%.2f%n", cash);
        System.out.printf("Total Deposited: $%.2f%n", totalDeposited);
        System.out.printf("%-8s %-8s %-10s %-10s %-12s %-12s%n",
                "Symbol", "Shares", "AvgCost", "Price", "Value ($)", "P/L ($)");

        double holdingsValue = 0.0;
        for (Map.Entry<String, Integer> entry : holdings.entrySet()) {
            String sym = entry.getKey();
            int shares = entry.getValue();
            Stock s = market.get(sym);
            double price = s != null ? s.getPrice() : 0.0;
            double totalCost = costBasis.getOrDefault(sym, 0.0);
            double avgCost = shares > 0 ? totalCost / shares : 0.0;
            double value = shares * price;
            double pnl = value - totalCost;
            holdingsValue += value;

            System.out.printf("%-8s %-8d $%-9.2f $%-9.2f $%-11.2f %s$%.2f%n",
                    sym, shares, avgCost, price, value, pnl >= 0 ? "+" : "", pnl);
        }

        double totalPortfolioValue = cash + holdingsValue;
        double overallPnl = totalPortfolioValue - totalDeposited;
        double returnPct = totalDeposited > 0 ? (overallPnl / totalDeposited) * 100.0 : 0.0;

        System.out.println("------------------------------------------------------------------");
        System.out.printf("Total Portfolio Value: $%.2f%n", totalPortfolioValue);
        System.out.printf("Overall P/L          : %s$%.2f (%s%.2f%%)%n",
                overallPnl >= 0 ? "+" : "", overallPnl, returnPct >= 0 ? "+" : "", returnPct);
    }

    public void nextTradingDay() {
        day++;
        for (Stock s : market.values()) {
            s.simulateNextDay(random);
        }
        recordHistory();
        System.out.println("Advanced to Trading Day " + day + ". Market prices updated.");
        displayMarket();
    }

    public void displayTransactions() {
        System.out.println("\n--- Transaction History ---");
        if (transactions.isEmpty()) {
            System.out.println("No transactions recorded yet.");
            return;
        }
        for (Transaction t : transactions) {
            System.out.println(t);
        }
    }

    public void displayPerformanceHistory() {
        System.out.println("\n--- Portfolio Performance Over Time ---");
        for (PortfolioPoint p : history) {
            System.out.println(p);
        }
    }

    public void depositCash(Scanner sc) {
        double amount = readPositiveDouble(sc, "Enter amount to deposit ($): ");
        if (amount <= 0) return;
        cash += amount;
        totalDeposited += amount;
        recordHistory();
        System.out.printf("Deposited $%.2f. New cash balance: $%.2f%n", amount, cash);
    }

    private void recordHistory() {
        double holdingsValue = 0.0;
        for (Map.Entry<String, Integer> entry : holdings.entrySet()) {
            Stock s = market.get(entry.getKey());
            if (s != null) {
                holdingsValue += entry.getValue() * s.getPrice();
            }
        }
        history.add(new PortfolioPoint(day, cash + holdingsValue, totalDeposited));
    }

    public void saveToFile() {
        try (PrintWriter out = new PrintWriter(new FileWriter(SAVE_FILE))) {
            out.println("META," + day + "," + cash + "," + totalDeposited);
            for (Stock s : market.values()) {
                out.println("PRICE," + s.getSymbol() + "," + s.getPrice() + "," + s.getPreviousPrice());
            }
            for (Map.Entry<String, Integer> entry : holdings.entrySet()) {
                String sym = entry.getKey();
                out.println("HOLD," + sym + "," + entry.getValue() + "," + costBasis.getOrDefault(sym, 0.0));
            }
            for (Transaction t : transactions) {
                out.println("TX," + t.toFileLine());
            }
            for (PortfolioPoint p : history) {
                out.println("HIST," + p.toFileLine());
            }
            System.out.println("Portfolio data saved to " + SAVE_FILE);
        } catch (IOException e) {
            System.out.println("Error saving portfolio data: " + e.getMessage());
        }
    }

    private void loadFromFile() {
        File file = new File(SAVE_FILE);
        if (!file.exists()) return;

        holdings.clear();
        costBasis.clear();
        transactions.clear();
        history.clear();

        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.startsWith("META,")) {
                    String[] p = line.split(",");
                    day = Integer.parseInt(p[1]);
                    cash = Double.parseDouble(p[2]);
                    totalDeposited = Double.parseDouble(p[3]);
                } else if (line.startsWith("PRICE,")) {
                    String[] p = line.split(",");
                    Stock s = market.get(p[1]);
                    if (s != null) {
                        s.setPrice(Double.parseDouble(p[2]));
                        s.setPreviousPrice(Double.parseDouble(p[3]));
                    }
                } else if (line.startsWith("HOLD,")) {
                    String[] p = line.split(",");
                    holdings.put(p[1], Integer.parseInt(p[2]));
                    costBasis.put(p[1], Double.parseDouble(p[3]));
                } else if (line.startsWith("TX,")) {
                    Transaction t = Transaction.fromFileLine(line.substring(3));
                    if (t != null) transactions.add(t);
                } else if (line.startsWith("HIST,")) {
                    PortfolioPoint pt = PortfolioPoint.fromFileLine(line.substring(5));
                    if (pt != null) history.add(pt);
                }
            }
        } catch (IOException | NumberFormatException e) {
            System.out.println("Error loading saved portfolio data: " + e.getMessage());
        }
    }

    private int readPositiveInt(Scanner sc, String prompt) {
        while (true) {
            System.out.print(prompt);
            String input = sc.nextLine().trim();
            try {
                int val = Integer.parseInt(input);
                if (val > 0) return val;
                System.out.println("Please enter a number greater than 0.");
            } catch (NumberFormatException e) {
                System.out.println("Invalid integer input. Try again.");
            }
        }
    }

    private double readPositiveDouble(Scanner sc, String prompt) {
        while (true) {
            System.out.print(prompt);
            String input = sc.nextLine().trim();
            try {
                double val = Double.parseDouble(input);
                if (val > 0) return val;
                System.out.println("Please enter an amount greater than 0.");
            } catch (NumberFormatException e) {
                System.out.println("Invalid number input. Try again.");
            }
        }
    }

    private int readInt(Scanner sc, String prompt) {
        while (true) {
            System.out.print(prompt);
            String input = sc.nextLine().trim();
            try {
                return Integer.parseInt(input);
            } catch (NumberFormatException e) {
                System.out.println("Please enter a valid option number.");
            }
        }
    }

    public static void main(String[] args) {
        StockTradingPlatform platform = new StockTradingPlatform();
        Scanner sc = new Scanner(System.in);

        while (true) {
            System.out.println("\n=== STOCK TRADING PLATFORM ===");
            System.out.println("1. View Market Data");
            System.out.println("2. Buy Stock");
            System.out.println("3. Sell Stock");
            System.out.println("4. View Portfolio");
            System.out.println("5. Next Trading Day");
            System.out.println("6. View Transaction History");
            System.out.println("7. View Portfolio Performance");
            System.out.println("8. Deposit Cash");
            System.out.println("9. Save & Exit");

            int choice = platform.readInt(sc, "Enter your choice: ");
            switch (choice) {
                case 1 -> platform.displayMarket();
                case 2 -> platform.buyStock(sc);
                case 3 -> platform.sellStock(sc);
                case 4 -> platform.displayPortfolio();
                case 5 -> platform.nextTradingDay();
                case 6 -> platform.displayTransactions();
                case 7 -> platform.displayPerformanceHistory();
                case 8 -> platform.depositCash(sc);
                case 9 -> {
                    platform.saveToFile();
                    System.out.println("Exiting Stock Trading Platform. Goodbye!");
                    sc.close();
                    return;
                }
                default -> System.out.println("Invalid choice. Please select between 1 and 9.");
            }
        }
    }
}