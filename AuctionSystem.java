import javax.swing.*;
import javax.swing.Timer;
import java.awt.*;
import java.awt.event.*;
import java.io.File;
import java.sql.*;
import java.util.*;
import java.util.List;

public class AuctionSystem {
    private JFrame frame;
    private JTextField itemNameField;
    private JTextField startingPriceField;
    private JTextField timerField;
    private JTextField manufactureDateField;
    private JCheckBox secondHandCheckbox;
    private JTextField bidAmountField;
    private JTextArea auctionLogArea;
    private JButton createAuctionButton;
    private JButton placeBidButton;
    private JButton uploadImageButton;
    private JButton resetButton;
    private JButton viewBiddingHistoryButton;
    private JLabel imageLabel;
    private JLabel timerLabel;
    private List<AuctionItem> auctionItems;
    private Timer timer;
    private String imagePath;
    private String highestBidder;
    private String loggedInBidder; // Stores the logged-in bidder's name

    private Connection connection;

    public AuctionSystem() {
        auctionItems = new ArrayList<>();
        connectToDatabase();
        showLoginDialog(); // Show login dialog at the start
    }

    /**
     * Displays a login dialog for bidders to enter their name.
     */
    private void showLoginDialog() {
        String bidderName = JOptionPane.showInputDialog(null, "Enter your name to log in:", "Bidder Login", JOptionPane.PLAIN_MESSAGE);

        if (bidderName == null || bidderName.trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "Bidder name is required to proceed.", "Login Error", JOptionPane.ERROR_MESSAGE);
            System.exit(0); // Exit if no name is provided
        } else {
            loggedInBidder = bidderName.trim();
            JOptionPane.showMessageDialog(null, "Welcome, " + loggedInBidder + "!", "Login Successful", JOptionPane.INFORMATION_MESSAGE);
            createGUI(); // Load the main auction GUI after login
        }
    }

    /**
     * Establishes a connection to the MySQL database.
     */
    private void connectToDatabase() {
        try {
            String url = "jdbc:mysql://localhost:3307/auction_db";
            String user = "root";
            String password = "12345";
            connection = DriverManager.getConnection(url, user, password);
            System.out.println("Database connected successfully.");
        } catch (SQLException e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(null, "Failed to connect to the database.", "Database Error", JOptionPane.ERROR_MESSAGE);
            System.exit(1);
        }
    }

    /**
     * Creates the main auction GUI.
     */
    private void createGUI() {
        frame = new JFrame("Auction System");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(800, 600);

        JPanel panel = new JPanel();
        panel.setLayout(new GridLayout(9, 2));

        itemNameField = new JTextField();
        startingPriceField = new JTextField();
        timerField = new JTextField();
        manufactureDateField = new JTextField();
        secondHandCheckbox = new JCheckBox("Second Hand");
        bidAmountField = new JTextField();

        createAuctionButton = new JButton("Create Auction");
        placeBidButton = new JButton("Place Bid");
        uploadImageButton = new JButton("Upload Image");
        resetButton = new JButton("Reset");
        viewBiddingHistoryButton = new JButton("View Bidding History");

        auctionLogArea = new JTextArea(10, 30);
        auctionLogArea.setEditable(false);
        JScrollPane scrollPane = new JScrollPane(auctionLogArea);

        imageLabel = new JLabel();
        timerLabel = new JLabel("Time Remaining:");

        panel.add(new JLabel("Item Name:"));
        panel.add(itemNameField);
        panel.add(new JLabel("Starting Price:"));
        panel.add(startingPriceField);
        panel.add(new JLabel("Auction Duration (seconds):"));
        panel.add(timerField);
        panel.add(new JLabel("Manufacture Date:"));
        panel.add(manufactureDateField);
        panel.add(new JLabel("Condition:"));
        panel.add(secondHandCheckbox);
        panel.add(new JLabel("Bid Amount:"));
        panel.add(bidAmountField);
        panel.add(createAuctionButton);
        panel.add(placeBidButton);
        panel.add(uploadImageButton);
        panel.add(resetButton);
        panel.add(viewBiddingHistoryButton);

        frame.getContentPane().add(BorderLayout.NORTH, panel);
        frame.getContentPane().add(BorderLayout.CENTER, scrollPane);
        frame.getContentPane().add(BorderLayout.SOUTH, imageLabel);
        frame.getContentPane().add(BorderLayout.EAST, timerLabel);

        createAuctionButton.addActionListener(new CreateAuctionListener());
        placeBidButton.addActionListener(new PlaceBidListener());
        uploadImageButton.addActionListener(new UploadImageListener());
        resetButton.addActionListener(new ResetListener());
        viewBiddingHistoryButton.addActionListener(e -> showBiddingHistory());

        frame.setVisible(true);
    }

    /**
     * Displays the bidding history for the last auction item.
     */
    private void showBiddingHistory() {
        if (auctionItems.isEmpty()) {
            auctionLogArea.append("No auction items available.\n");
            return;
        }

        AuctionItem auctionItem = auctionItems.get(auctionItems.size() - 1);
        if (auctionItem.getBidders().isEmpty()) {
            auctionLogArea.append("No bids have been placed for \"" + auctionItem.getItemName() + "\" yet.\n");
        } else {
            auctionLogArea.append("Bidding history for \"" + auctionItem.getItemName() + "\":\n");
            for (String bidder : auctionItem.getBidders()) {
                auctionLogArea.append("- " + bidder + " bid " + auctionItem.getBidAmountByBidder(bidder) + "\n");
            }
        }
    }

    /**
     * Listener for the Create Auction button.
     */
    private class CreateAuctionListener implements ActionListener {
        public void actionPerformed(ActionEvent e) {
            String itemName = itemNameField.getText().trim();
            String startingPriceText = startingPriceField.getText().trim();
            String timerText = timerField.getText().trim();
            String manufactureDate = manufactureDateField.getText().trim();
            boolean isSecondHand = secondHandCheckbox.isSelected();

            if (itemName.isEmpty() || startingPriceText.isEmpty() || timerText.isEmpty()) {
                auctionLogArea.append("All fields are required to create an auction.\n");
                return;
            }

            double startingPrice;
            int auctionDuration;
            try {
                startingPrice = Double.parseDouble(startingPriceText);
                auctionDuration = Integer.parseInt(timerText);
            } catch (NumberFormatException ex) {
                auctionLogArea.append("Invalid number format in starting price or duration.\n");
                return;
            }

            AuctionItem auctionItem = new AuctionItem(itemName, startingPrice, auctionDuration, manufactureDate, isSecondHand);
            auctionItems.add(auctionItem);
            auctionLogArea.append("Auction created for: " + itemName + "\n");

            if (timer != null) {
                timer.stop();
            }

            timer = new Timer(1000, new ActionListener() {
                int remainingTime = auctionDuration;

                @Override
                public void actionPerformed(ActionEvent e) {
                    if (remainingTime > 0) {
                        timerLabel.setText("Time Remaining: " + remainingTime + " seconds");
                        remainingTime--;
                    } else {
                        auctionItem.setActive(false);
                        timer.stop();
                        timerLabel.setText("Auction Ended");
                        auctionLogArea.append("Auction ended for: " + itemName + ". Winning bid: " + auctionItem.getCurrentBid() + "\n");
                    }
                }
            });
            timer.start();
        }
    }

    /**
     * Listener for the Place Bid button.
     */
    private class PlaceBidListener implements ActionListener {
        public void actionPerformed(ActionEvent e) {
            if (auctionItems.isEmpty()) {
                auctionLogArea.append("No active auctions to bid on.\n");
                return;
            }

            AuctionItem auctionItem = auctionItems.get(auctionItems.size() - 1);

            if (!auctionItem.isActive()) {
                auctionLogArea.append("Auction \"" + auctionItem.getItemName() + "\" has ended. No more bids are accepted.\n");
                return;
            }

            String bidAmountText = bidAmountField.getText().trim();

            if (bidAmountText.isEmpty()) {
                auctionLogArea.append("Please enter your bid amount.\n");
                return;
            }

            double userBid;
            try {
                userBid = Double.parseDouble(bidAmountText);
            } catch (NumberFormatException ex) {
                auctionLogArea.append("Invalid bid amount. Please enter a valid number.\n");
                return;
            }

            double currentBid = auctionItem.getCurrentBid();

            if (userBid <= currentBid) {
                auctionLogArea.append("Your bid must be higher than the current bid of " + currentBid + ".\n");
                return;
            }

            auctionItem.setCurrentBid(userBid);
            auctionItem.addBidder(loggedInBidder, userBid);

            String sql = "INSERT INTO bids (auction_item_id, bidder_name, bid_amount) VALUES (?, ?, ?)";
            try (PreparedStatement pstmt = connection.prepareStatement(sql)) {
                pstmt.setInt(1, auctionItem.getId());
                pstmt.setString(2, loggedInBidder);
                pstmt.setDouble(3, userBid);
                pstmt.executeUpdate();
                auctionLogArea.append(loggedInBidder + " placed a bid: " + userBid + "\n");
            } catch (SQLException ex) {
                ex.printStackTrace();
                auctionLogArea.append("Error placing bid: " + ex.getMessage() + "\n");
            }
        }
    }

    private class UploadImageListener implements ActionListener {
        public void actionPerformed(ActionEvent e) {
            JFileChooser fileChooser = new JFileChooser();
            int option = fileChooser.showOpenDialog(frame);
            if (option == JFileChooser.APPROVE_OPTION) {
                File file = fileChooser.getSelectedFile();
                imagePath = file.getAbsolutePath();
                imageLabel.setIcon(new ImageIcon(imagePath));
                auctionLogArea.append("Image uploaded: " + imagePath + "\n");
            }
        }
    }

    private class ResetListener implements ActionListener {
        public void actionPerformed(ActionEvent e) {
            itemNameField.setText("");
            startingPriceField.setText("");
            timerField.setText("");
            manufactureDateField.setText("");
            secondHandCheckbox.setSelected(false);
            bidAmountField.setText("");
            imageLabel.setIcon(null);
            auctionLogArea.setText("");
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new AuctionSystem());
    }
}

/**
 * Class representing an auction item.
 */
class AuctionItem {
    private static int nextId = 1;
    private int id;
    private String itemName;
    private double startingPrice;
    private double currentBid;
    private int duration;
    private String manufactureDate;
    private boolean isSecondHand;
    private boolean isActive;
    private List<String> bidders;
    private Map<String, Double> bidderToBidAmount;

    public AuctionItem(String itemName, double startingPrice, int duration, String manufactureDate, boolean isSecondHand) {
        this.id = nextId++;
        this.itemName = itemName;
        this.startingPrice = startingPrice;
        this.currentBid = startingPrice;
        this.duration = duration;
        this.manufactureDate = manufactureDate;
        this.isSecondHand = isSecondHand;
        this.isActive = true;
        this.bidders = new ArrayList<>();
        this.bidderToBidAmount = new HashMap<>();
    }

    public int getId() { return id; }
    public String getItemName() { return itemName; }
    public double getCurrentBid() { return currentBid; }
    public boolean isActive() { return isActive; }
    public List<String> getBidders() { return bidders; }

    public void setCurrentBid(double bid) {
        this.currentBid = bid;
    }

    public void setActive(boolean active) {
        this.isActive = active;
    }

    public void addBidder(String bidder, double bidAmount) {
        bidders.add(bidder);
        bidderToBidAmount.put(bidder, bidAmount);
    }

    public double getBidAmountByBidder(String bidder) {
        return bidderToBidAmount.getOrDefault(bidder, 0.0);
    }
}
