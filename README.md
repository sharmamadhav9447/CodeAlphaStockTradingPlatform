---

### 2. `CodeAlpha_StockTradingPlatform/README.md`

```markdown
# Stock Trading Platform

A console-based Java application built as part of the **CodeAlpha Java Programming Internship** that simulates stock market trading, portfolio tracking, and persistent account storage.

## Features
- View live simulated market prices for 5 stocks (`AAPL`, `GOOG`, `MSFT`, `TSLA`, `AMZN`)
- Buy and sell shares with balance and holding validations
- Advance simulated trading days with random daily price changes (`-5%` to `+5%`)
- Track portfolio holdings, average cost, profit/loss (`P/L`), and return percentage over time
- Deposit cash and view full transaction history
- Save and reload portfolio state automatically using `portfolio.txt`

## Technologies Used
- **Language:** Java (JDK 21)
- **Concepts:** Object-Oriented Programming (`Stock`, `Transaction`, `PortfolioPoint`), `LinkedHashMap`, `ArrayList`, File I/O (`PrintWriter`, `BufferedReader`)

## How to Run
```bash
javac StockTradingPlatform.java
java StockTradingPlatform
