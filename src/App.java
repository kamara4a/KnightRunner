import javax.swing.JFrame;
import javax.swing.*;

public class App {
    public static void main(String[] args) throws Exception {
        int boardwidth = 900;  // Increased width for better medieval aesthetic
        int boardheight = 300; // Increased height for parallax layers

        JFrame frame = new JFrame("KNIGHT RUNNER");
        
        // Set window icon (you can add a knight icon image if available)
        // frame.setIconImage(new ImageIcon(App.class.getResource("/Knight/icon.png")).getImage());
        
        frame.setSize(boardwidth, boardheight);
        frame.setLocationRelativeTo(null);
        frame.setResizable(true); // Enable resizing for responsive design
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setMinimumSize(new java.awt.Dimension(600, 200)); // Set minimum size
        
        // Set background color to match medieval theme
        frame.getContentPane().setBackground(new java.awt.Color(34, 139, 34));

        MedievalKnightRunner knightRunner = new MedievalKnightRunner();
        frame.add(knightRunner);
        frame.pack();
        knightRunner.requestFocus();
        frame.setVisible(true);
        
        // Optional: Add window state change listener for fullscreen capability
        frame.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(java.awt.event.KeyEvent e) {
                if (e.getKeyCode() == java.awt.event.KeyEvent.VK_F11) {
                    // Toggle fullscreen (optional enhancement)
                    if (frame.getExtendedState() == JFrame.MAXIMIZED_BOTH) {
                        frame.setExtendedState(JFrame.NORMAL);
                    } else {
                        frame.setExtendedState(JFrame.MAXIMIZED_BOTH);
                    }
                }
            }
        });
    }
}