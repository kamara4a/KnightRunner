import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.Collections;
import java.io.*;
import javax.swing.*;

public class MedievalKnightRunner extends JPanel implements ActionListener, KeyListener, ComponentListener {
    int boardwidth = 750;
    int boardheight = 250;

    // Constants for better code organization
    private static final int JUMP_VELOCITY = -11;
    private static final int GRAVITY = 1;
    private static final int OBSTACLE_SPEED = -7;
    private static final int COLLISION_PADDING = 5;
    private static final String HIGH_SCORE_FILE = "highscores.txt";
    
    // Enhanced obstacle distance constants
    private static final int MIN_OBSTACLE_DISTANCE = 120;  // Minimum distance between any two obstacles
    private static final int MIN_GROUND_TO_BIRD_DISTANCE = 120; // Minimum distance from ground obstacle to bird
    private static final int MIN_BIRD_TO_GROUND_DISTANCE = 120;  // Minimum distance from bird to ground obstacle
    private static final int MIN_GROUND_TO_GROUND_DISTANCE = 120; // Minimum distance between ground obstacles

    // Scaling factors for responsive design
    private double scaleX = 1.0;
    private double scaleY = 1.0;
    private int originalWidth = 750;
    private int originalHeight = 250;

    // Game States
    enum GameState {
        MENU, PLAYING, GAME_OVER, NAME_ENTRY
    }
    GameState currentState = GameState.MENU;

    // Knight Animation States
    enum KnightState {
        RUNNING, JUMPING, BETWEEN_JUMP_FALL, FALLING, SLIDING_START, SLIDING, SLIDING_END, DEAD
    }
    KnightState knightState = KnightState.RUNNING;
    private int animationTimer = 0;
    private static final int SLIDE_START_DURATION = 8; // frames
    private static final int SLIDE_END_DURATION = 8; // frames

    // Simplified Background Images (3 layers only)
    Image skyBackground;
    Image groundLayer1;
    Image groundLayer2;
    
    // Ground scrolling offsets (only for ground layers)
    double groundLayer1Offset = 0;
    double groundLayer2Offset = 0;
    private static final double GROUND_SCROLL_SPEED = 2.0;

    //Knight Images
    Image knightRunImg;
    Image knightJumpImg;
    Image knightBetweenJumpFallImg;
    Image knightFallImg;
    Image knightDeathImg;
    Image knightSlideStartImg;
    Image knightSlideImg;
    Image knightSlideEndImg;

    // Obstacle Images
    Image bush1Img;
    Image bush2Img;
    Image stone1Img;
    Image stone2Img;
    Image birdImg;

    // High Score System with names
    ArrayList<HighScoreEntry> highScores = new ArrayList<>();
    private boolean isCurrentScoreNewHighScore = false;
    private String playerName = "";

    // Particle system for magical forest effect
    ArrayList<Particle> particles = new ArrayList<>();

    class HighScoreEntry {
        String name;
        int score;
        
        HighScoreEntry(String name, int score) {
            this.name = name;
            this.score = score;
        }
    }

    class Particle {
        double x, y;
        double velocityX, velocityY;
        int size;
        Color color;
        int life;
        int maxLife;
        
        Particle(double x, double y) {
            this.x = x;
            this.y = y;
            this.velocityX = -0.5 - Math.random() * 1.5; // Move left at varying speeds
            this.velocityY = Math.random() * 0.8 - 0.4; // Slight vertical drift
            this.size = (int)(2 + Math.random() * 4);
            this.maxLife = 60 + (int)(Math.random() * 120);
            this.life = maxLife;
            
            // Forest-themed colors (golden leaves, green sparkles)
            if (Math.random() < 0.7) {
                // Golden/yellow particles
                this.color = new Color(255, 215 + (int)(Math.random() * 40), 0, 150);
            } else {
                // Green particles
                this.color = new Color(50 + (int)(Math.random() * 100), 200, 50, 120);
            }
        }
        
        void update() {
            x += velocityX;
            y += velocityY;
            life--;
            
            // Fade out over time
            int alpha = (int)(150 * ((double)life / maxLife));
            Color oldColor = color;
            color = new Color(oldColor.getRed(), oldColor.getGreen(), oldColor.getBlue(), Math.max(0, alpha));
        }
        
        boolean isOffScreen() {
            return x < -10 || life <= 0;
        }
    }

    class Block {
        int x;
        int y;
        int width;
        int height;
        String type; // "bush", "stone", or "bird"

        Image img;

        Block(int x, int y, int width, int height, Image img, String type) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.img = img;
            this.type = type;
        }
    }

    //Knight - using original dimensions, scaling applied during rendering
    int originalKnightWidth = 88;
    int originalKnightHeight = 94;
    int originalKnightX = 50;
    
    // Ground system - original dimensions
    int originalGroundHeight = 20;
    int originalKnightY = originalHeight - originalKnightHeight - originalGroundHeight;

    Block knight;

    //Obstacles - original dimensions
    int originalBushWidth = 50;
    int originalStoneWidth = 45;
    int originalObstacleHeight = 60;
    int originalObstacleX = 700;
    int originalObstacleY = originalHeight - originalObstacleHeight - originalGroundHeight + 18; // Adjusted for ground height
    
    //birds - original dimensions
    int originalBirdWidth = 46;
    int originalBirdHeight = 40;
    int originalBirdX = 700;
    int[] originalBirdYPositions = {
        originalHeight - 90 - originalGroundHeight,  // Medium  
        originalHeight - 60 - originalGroundHeight   // Low
    };
    
    ArrayList <Block> obstacleArray;

    //physics - balanced bird speed for animation visibility without blocking gameplay
    int velocityX = OBSTACLE_SPEED;   //obstacles moving to left speed
    int birdVelocityX = -7;          //slightly slower than ground obstacles but fast enough to clear path
    int velocityY = 0; //knight jump speed
    int gravity = GRAVITY;

    boolean gameOver = false;
    boolean isSliding = false; // Track if knight is sliding

    int score = 0;
    private int frameCount = 0; // For score timing
    
    Timer gameLoop;
    Timer placeObstacleTimer;
    Timer particleTimer;

    public MedievalKnightRunner(){
        setPreferredSize(new Dimension(boardwidth, boardheight));
        setBackground(new Color(34, 139, 34)); // Forest green fallback
        setFocusable(true);
        addKeyListener(this);
        addComponentListener(this);

        // Load the 3 background images
        try {
            java.net.URL resource = getClass().getResource("/Background/Sky_Background.png");
            if (resource != null) {
                skyBackground = new ImageIcon(resource).getImage();
                System.out.println("Successfully loaded: sky_background.png");
            } else {
                System.out.println("Could not find: sky_background.png");
                skyBackground = createFallbackSkyBackground();
            }
        } catch (Exception e) {
            System.err.println("Error loading sky_background.png: " + e.getMessage());
            skyBackground = createFallbackSkyBackground();
        }

        try {
            java.net.URL resource = getClass().getResource("/Background/layer1.png");
            if (resource != null) {
                groundLayer1 = new ImageIcon(resource).getImage();
                System.out.println("Successfully loaded: layer_1.png");
            } else {
                System.out.println("Could not find: layer_1.png");
                groundLayer1 = createFallbackGroundLayer(1);
            }
        } catch (Exception e) {
            System.err.println("Error loading layer_1.png: " + e.getMessage());
            groundLayer1 = createFallbackGroundLayer(1);
        }

        try {
            java.net.URL resource = getClass().getResource("/Background/layer2.png");
            if (resource != null) {
                groundLayer2 = new ImageIcon(resource).getImage();
                System.out.println("Successfully loaded: layer_2.png");
            } else {
                System.out.println("Could not find: layer_2.png");
                groundLayer2 = createFallbackGroundLayer(2);
            }
        } catch (Exception e) {
            System.err.println("Error loading layer_2.png: " + e.getMessage());
            groundLayer2 = createFallbackGroundLayer(2);
        }

        // Load knight images with error handling
        try {
            knightRunImg = new ImageIcon(getClass().getResource("/Knight/Run.gif")).getImage();
        } catch (Exception e) {
            System.err.println("Could not load /Knight/Run.gif - using fallback");
            knightRunImg = createFallbackKnight();
        }
        
        try {
            knightJumpImg = new ImageIcon(getClass().getResource("/Knight/Jump.gif")).getImage();
        } catch (Exception e) {
            System.err.println("Could not load /Knight/Jump.gif - using fallback");
            knightJumpImg = knightRunImg; // Use run image as fallback
        }
        
        try {
            knightBetweenJumpFallImg = new ImageIcon(getClass().getResource("/Knight/BetweenJumpFall.gif")).getImage();
        } catch (Exception e) {
            System.err.println("Could not load /Knight/BetweenJumpFall.gif - using fallback");
            knightBetweenJumpFallImg = knightRunImg;
        }
        
        try {
            knightFallImg = new ImageIcon(getClass().getResource("/Knight/Fall.gif")).getImage();
        } catch (Exception e) {
            System.err.println("Could not load /Knight/Fall.gif - using fallback");
            knightFallImg = knightRunImg;
        }
        
        try {
            knightDeathImg = new ImageIcon(getClass().getResource("/Knight/Death.gif")).getImage();
        } catch (Exception e) {
            System.err.println("Could not load /Knight/Death.gif - using fallback");
            knightDeathImg = knightRunImg;
        }
        
        try {
            knightSlideStartImg = new ImageIcon(getClass().getResource("/Knight/SlideStart.gif")).getImage();
        } catch (Exception e) {
            System.err.println("Could not load /Knight/SlideStart.gif - using fallback");
            knightSlideStartImg = knightRunImg;
        }
        
        try {
            knightSlideImg = new ImageIcon(getClass().getResource("/Knight/Slide.gif")).getImage();
        } catch (Exception e) {
            System.err.println("Could not load /Knight/Slide.gif - using fallback");
            knightSlideImg = knightRunImg;
        }
        
        try {
            knightSlideEndImg = new ImageIcon(getClass().getResource("/Knight/SlideEnd.gif")).getImage();
        } catch (Exception e) {
            System.err.println("Could not load /Knight/SlideEnd.gif - using fallback");
            knightSlideEndImg = knightRunImg;
        }

        // Load obstacle images with error handling
        try {
            bush1Img = new ImageIcon(getClass().getResource("/Bushes/Bush1.png")).getImage();
        } catch (Exception e) {
            System.err.println("Could not load /Bushes/Bush1.png - using fallback");
            bush1Img = createFallbackObstacle("bush");
        }
        
        try {
            bush2Img = new ImageIcon(getClass().getResource("/Bushes/Bush2.png")).getImage();
        } catch (Exception e) {
            System.err.println("Could not load /Bushes/Bush2.png - using fallback");
            bush2Img = bush1Img;
        }
        
        try {
            stone1Img = new ImageIcon(getClass().getResource("/Stones/Stone1.png")).getImage();
        } catch (Exception e) {
            System.err.println("Could not load /Stones/Stone1.png - using fallback");
            stone1Img = createFallbackObstacle("stone");
        }
        
        try {
            stone2Img = new ImageIcon(getClass().getResource("/Stones/Stone2.png")).getImage();
        } catch (Exception e) {
            System.err.println("Could not load /Stones/Stone2.png - using fallback");
            stone2Img = stone1Img;
        }
        
        try {
            birdImg = new ImageIcon(getClass().getResource("/Flying/flying.gif")).getImage();
            System.out.println("Successfully loaded: /Flying/flying.gif");
        } catch (Exception e) {
            System.err.println("Could not load /Flying/flying.gif - using fallback");
            birdImg = createFallbackObstacle("bird");
        }

        // Load high scores
        loadHighScores();

        // Initialize knight with original dimensions
        knight = new Block(originalKnightX, originalKnightY, originalKnightWidth, originalKnightHeight, knightRunImg, "knight");

        // Initialize obstacle array
        obstacleArray = new ArrayList<Block>();

        // Initialize particle system
        particles = new ArrayList<Particle>();
        
        // Start particle timer (runs continuously for magical forest effect)
        particleTimer = new Timer(100, new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                updateParticles();
            }
        });
        particleTimer.start();
    }

    // Create fallback backgrounds if image loading fails
    private Image createFallbackSkyBackground() {
        int width = 800;
        int height = 300;
        java.awt.image.BufferedImage fallback = new java.awt.image.BufferedImage(width, height, java.awt.image.BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = fallback.createGraphics();
        
        // Create a sky gradient
        GradientPaint skyGradient = new GradientPaint(0, 0, new Color(135, 206, 235), 0, height, new Color(176, 224, 230));
        g2d.setPaint(skyGradient);
        g2d.fillRect(0, 0, width, height);
        
        // Add some simple clouds
        g2d.setColor(new Color(255, 255, 255, 180));
        g2d.fillOval(100, 50, 80, 40);
        g2d.fillOval(300, 30, 100, 50);
        g2d.fillOval(500, 60, 90, 45);
        
        g2d.dispose();
        return fallback;
    }
    
    private Image createFallbackGroundLayer(int layer) {
        int width = 800;
        int height = 300;
        java.awt.image.BufferedImage fallback = new java.awt.image.BufferedImage(width, height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2d = fallback.createGraphics();
        
        if (layer == 1) {
            // Back ground layer - distant hills
            g2d.setColor(new Color(34, 139, 34, 200));
            int[] hillX = {0, 100, 200, 300, 400, 500, 600, 700, 800};
            int[] hillY = {height, height-80, height-60, height-90, height-70, height-85, height-75, height-80, height};
            g2d.fillPolygon(hillX, hillY, hillX.length);
        } else {
            // Front ground layer - immediate ground
            g2d.setColor(new Color(101, 67, 33)); // Brown ground
            g2d.fillRect(0, height - 50, width, 50);
            
            // Add some grass texture
            g2d.setColor(new Color(34, 139, 34));
            for (int i = 0; i < width; i += 10) {
                int grassHeight = 5 + (int)(Math.random() * 8);
                g2d.fillRect(i, height - 50, 8, grassHeight);
            }
        }
        
        g2d.dispose();
        return fallback;
    }

    // Create fallback images for knight and obstacles
    private Image createFallbackKnight() {
        java.awt.image.BufferedImage fallback = new java.awt.image.BufferedImage(88, 94, java.awt.image.BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = fallback.createGraphics();
        g2d.setColor(new Color(139, 69, 19)); // Brown for knight
        g2d.fillRect(10, 10, 68, 74);
        g2d.setColor(Color.GRAY);
        g2d.fillRect(15, 15, 58, 20); // Helmet
        g2d.dispose();
        return fallback;
    }
    
    private Image createFallbackObstacle(String type) {
        java.awt.image.BufferedImage fallback = new java.awt.image.BufferedImage(50, 60, java.awt.image.BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = fallback.createGraphics();
        
        switch (type) {
            case "bush":
                g2d.setColor(new Color(34, 139, 34));
                g2d.fillOval(5, 20, 40, 35);
                break;
            case "stone":
                g2d.setColor(Color.GRAY);
                g2d.fillRect(10, 25, 30, 30);
                break;
            case "bird":
                g2d.setColor(Color.BLACK);
                g2d.fillOval(15, 20, 20, 15);
                break;
        }
        
        g2d.dispose();
        return fallback;
    }

    // Component listener methods for responsive design
    @Override
    public void componentResized(ComponentEvent e) {
        Dimension newSize = getSize();
        scaleX = (double)newSize.width / originalWidth;
        scaleY = (double)newSize.height / originalHeight;
        
        // Update board dimensions
        boardwidth = newSize.width;
        boardheight = newSize.height;
        
        repaint();
    }

    @Override
    public void componentMoved(ComponentEvent e) {}
    @Override
    public void componentShown(ComponentEvent e) {}
    @Override
    public void componentHidden(ComponentEvent e) {}

    private void updateParticles() {
        // Add new magical particles
        if (Math.random() < 0.4) {
            particles.add(new Particle(boardwidth + 10, Math.random() * boardheight * 0.8));
        }
        
        // Update existing particles
        for (int i = particles.size() - 1; i >= 0; i--) {
            Particle p = particles.get(i);
            p.update();
            if (p.isOffScreen()) {
                particles.remove(i);
            }
        }
        
        // Limit particle count
        while (particles.size() > 30) {
            particles.remove(0);
        }
    }

    // Knight Animation State Management
    private void updateKnightAnimation() {
        animationTimer++;
        
        switch (knightState) {
            case SLIDING_START:
                knight.img = knightSlideStartImg;
                if (animationTimer >= SLIDE_START_DURATION) {
                    knightState = KnightState.SLIDING;
                    animationTimer = 0;
                }
                break;
                
            case SLIDING:
                knight.img = knightSlideImg;
                if (!isSliding) { // Player released slide key
                    knightState = KnightState.SLIDING_END;
                    animationTimer = 0;
                }
                break;
                
            case SLIDING_END:
                knight.img = knightSlideEndImg;
                if (animationTimer >= SLIDE_END_DURATION) {
                    knightState = KnightState.RUNNING;
                    animationTimer = 0;
                }
                break;
                
            case JUMPING:
                knight.img = knightJumpImg;
                if (velocityY > -5) { // Transition to between jump fall
                    knightState = KnightState.BETWEEN_JUMP_FALL;
                    animationTimer = 0;
                }
                break;
                
            case BETWEEN_JUMP_FALL:
                knight.img = knightBetweenJumpFallImg;
                if (velocityY > 5) { // Transition to falling
                    knightState = KnightState.FALLING;
                    animationTimer = 0;
                }
                break;
                
            case FALLING:
                knight.img = knightFallImg;
                if (knight.y >= originalKnightY) { // Landed
                    knightState = KnightState.RUNNING;
                    animationTimer = 0;
                }
                break;
                
            case RUNNING:
                knight.img = knightRunImg;
                break;
                
            case DEAD:
                knight.img = knightDeathImg;
                break;
        }
    }

    // High Score Management with names
    private void loadHighScores() {
        highScores.clear();
        try {
            File file = new File(HIGH_SCORE_FILE);
            if (file.exists()) {
                BufferedReader reader = new BufferedReader(new FileReader(file));
                String line;
                while ((line = reader.readLine()) != null) {
                    String[] parts = line.split(",");
                    if (parts.length >= 2) {
                        try {
                            String name = parts[0].trim();
                            int score = Integer.parseInt(parts[1].trim());
                            highScores.add(new HighScoreEntry(name, score));
                        } catch (NumberFormatException e) {
                            // Skip invalid lines
                        }
                    }
                }
                reader.close();
            }
        } catch (IOException e) {
            System.err.println("Error loading high scores: " + e.getMessage());
        }
        
        // Ensure we have at least 5 scores (fill with default entries if needed)
        while (highScores.size() < 5) {
            highScores.add(new HighScoreEntry("Anonymous", 0));
        }
        
        // Sort in descending order by score and keep only top 5
        Collections.sort(highScores, (a, b) -> Integer.compare(b.score, a.score));
        while (highScores.size() > 5) {
            highScores.remove(5);
        }
    }

    private void saveHighScores() {
        try {
            BufferedWriter writer = new BufferedWriter(new FileWriter(HIGH_SCORE_FILE));
            for (HighScoreEntry entry : highScores) {
                writer.write(entry.name + "," + entry.score + "\n");
            }
            writer.close();
        } catch (IOException e) {
            System.err.println("Error saving high scores: " + e.getMessage());
        }
    }

    private void addHighScore(String name, int newScore) {
        highScores.add(new HighScoreEntry(name, newScore));
        Collections.sort(highScores, (a, b) -> Integer.compare(b.score, a.score));
        while (highScores.size() > 5) {
            highScores.remove(5);
        }
        saveHighScores();
    }

    private boolean isNewHighScore(int score) {
        return highScores.size() < 5 || score > highScores.get(4).score;
    }

    // Game State Management
    private void startGame() {
        currentState = GameState.PLAYING;
        gameOver = false;
        isSliding = false;
        isCurrentScoreNewHighScore = false;
        score = 0;
        frameCount = 0;
        knightState = KnightState.RUNNING;
        animationTimer = 0;
        
        // Reset knight to original position
        knight.y = originalKnightY;
        knight.img = knightRunImg;
        velocityY = 0;
        
        // Clear obstacles 
        obstacleArray.clear();
        
        // Reset ground offsets
        groundLayer1Offset = 0;
        groundLayer2Offset = 0;
        
        // Start timers
        gameLoop = new Timer(1000/60, this);
        gameLoop.start();
        
        // Start obstacle placement timer with enhanced timing for better spacing
        placeObstacleTimer = new Timer(1400 + (int)(Math.random() * 600), new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                placeObstacle();
                // Vary the delay for next obstacle (1400-2000ms randomly) - slightly longer for better spacing
                placeObstacleTimer.setDelay(1500 + (int)(Math.random() * 600));
            }
        });
        placeObstacleTimer.start();
    }

    private void endGame() {
        gameOver = true;
        knightState = KnightState.DEAD;
        
        // Check if this is a new high score BEFORE changing state
        isCurrentScoreNewHighScore = isNewHighScore(score);
        
        // Stop game timers
        if (gameLoop != null) gameLoop.stop();
        if (placeObstacleTimer != null) placeObstacleTimer.stop();
        
        // If it's a high score, go to name entry, otherwise go to game over
        if (isCurrentScoreNewHighScore) {
            currentState = GameState.NAME_ENTRY;
            SwingUtilities.invokeLater(() -> {
                String name = JOptionPane.showInputDialog(this, 
                    "New High Score! Enter your name:", 
                    "High Score", 
                    JOptionPane.PLAIN_MESSAGE);
                if (name == null || name.trim().isEmpty()) {
                    name = "Anonymous";
                }
                playerName = name.trim();
                addHighScore(playerName, score);
                currentState = GameState.GAME_OVER;
                repaint();
            });
        } else {
            currentState = GameState.GAME_OVER;
        }
    }

    private void returnToMenu() {
        currentState = GameState.MENU;
        gameOver = false;
        isCurrentScoreNewHighScore = false;
        knightState = KnightState.RUNNING;
        loadHighScores(); // Refresh high scores display
        repaint();
    }

    // Enhanced obstacle placement with smart distance management
    public void placeObstacle(){
        if(gameOver || currentState != GameState.PLAYING) {
            return;
        }

        double patternChance = Math.random();
        
        // 25% chance for obstacle combinations/patterns (reduced to ensure better spacing)
        if(patternChance < 0.25 && canPlacePattern()) {
            placeObstaclePattern();
        } else {
            // 75% chance for single obstacles with smart spacing
            placeSingleObstacle();
        }

        // Clean up old obstacles
        if (obstacleArray.size() > 15) {
            obstacleArray.remove(0);
        }
    }

    // Check if we can place a pattern without creating impossible combinations
    private boolean canPlacePattern() {
        if (obstacleArray.isEmpty()) return true;
        
        // Find the rightmost obstacle
        int rightmostX = 0;
        for (Block obstacle : obstacleArray) {
            if (obstacle.x > rightmostX) {
                rightmostX = obstacle.x;
            }
        }
        
        // Ensure enough space for a pattern (need at least 300 pixels for safe pattern placement)
        return (originalObstacleX - rightmostX) >= 300;
    }
    
    private void placeObstaclePattern() {
        double patternType = Math.random();
        
        if(patternType < 0.4) {
            // Pattern 1: Ground obstacle followed by bird (slide then jump)
            int groundX = getNextSafeGroundPosition();
            placeSingleGroundObstacle(groundX);
            
            int birdX = groundX + MIN_GROUND_TO_BIRD_DISTANCE + (int)(Math.random() * 40) + 50;
            int birdYIndex = (int)(Math.random() * 2);
            int birdY = originalBirdYPositions[birdYIndex];
            Block bird = new Block(birdX, birdY + 17, originalBirdWidth, originalBirdHeight, birdImg, "bird");
            obstacleArray.add(bird);
        } 
        else if(patternType < 0.7) {
            // Pattern 2: Two ground obstacles with safe jumping gap
            int firstGroundX = getNextSafeGroundPosition();
            placeSingleGroundObstacle(firstGroundX);
            
            int secondGroundX = firstGroundX + MIN_GROUND_TO_GROUND_DISTANCE + (int)(Math.random() * 30) + 50;
            placeSingleGroundObstacle(secondGroundX);
        }
        else {
            // Pattern 3: Bird followed by ground obstacle (jump then slide/jump)
            int birdX = getNextSafeBirdPosition();
            int birdYIndex = (int)(Math.random() * 2);
            int birdY = originalBirdYPositions[birdYIndex];
            Block bird = new Block(birdX, birdY + 15, originalBirdWidth, originalBirdHeight, birdImg, "bird");
            obstacleArray.add(bird);
            
            int groundX = birdX + MIN_BIRD_TO_GROUND_DISTANCE + (int)(Math.random() * 30) + 50;
            placeSingleGroundObstacle(groundX);
        }
    }
    
    private void placeSingleObstacle() {
        double obstacleTypeChance = Math.random();
        
        if(obstacleTypeChance > 0.60) {
            // Place bird (40% chance)
            int birdX = getNextSafeBirdPosition();
            int birdYIndex = (int)(Math.random() * 2);
            int birdY = originalBirdYPositions[birdYIndex];
            // Add some vertical variation to bird height (but keep it reasonable)
            int heightVariation = (int)(Math.random() * 20 - 10); // ±10 pixels
            Block bird = new Block(birdX, birdY + 15 + heightVariation, 
                                 originalBirdWidth, originalBirdHeight, birdImg, "bird");
            obstacleArray.add(bird);
        } else {
            // Place ground obstacle (60% chance)
            int groundX = getNextSafeGroundPosition();
            placeSingleGroundObstacle(groundX);
        }
    }

    // Get next safe position for ground obstacles
    private int getNextSafeGroundPosition() {
        int proposedX = originalObstacleX + (int)(Math.random() * 50 - 25); // ±25 pixels variation
        
        if (obstacleArray.isEmpty()) {
            return proposedX;
        }
        
        // Find the rightmost obstacle
        int rightmostX = 0;
        String rightmostType = "";
        for (Block obstacle : obstacleArray) {
            if (obstacle.x > rightmostX) {
                rightmostX = obstacle.x;
                rightmostType = obstacle.type;
            }
        }
        
        // Calculate minimum distance based on the type of the last obstacle
        int minDistance;
        if (rightmostType.equals("bird")) {
            minDistance = MIN_BIRD_TO_GROUND_DISTANCE;
        } else {
            minDistance = MIN_GROUND_TO_GROUND_DISTANCE;
        }
        
        // Ensure safe distance
        int safeX = Math.max(proposedX, rightmostX + minDistance);
        return safeX;
    }

    // Get next safe position for bird obstacles
    private int getNextSafeBirdPosition() {
        int proposedX = originalObstacleX + (int)(Math.random() * 50 - 25); 
        
        if (obstacleArray.isEmpty()) {
            return proposedX;
        }
        
        // Find the rightmost obstacle
        int rightmostX = 0;
        String rightmostType = "";
        for (Block obstacle : obstacleArray) {
            if (obstacle.x > rightmostX) {
                rightmostX = obstacle.x;
                rightmostType = obstacle.type;
            }
        }
        
        // Calculate minimum distance based on the type of the last obstacle
        int minDistance;
        if (rightmostType.equals("bird")) {
            minDistance = MIN_OBSTACLE_DISTANCE + 20; // Extra space between birds
        } else {
            minDistance = MIN_GROUND_TO_BIRD_DISTANCE;
        }
        
        // Ensure safe distance
        int safeX = Math.max(proposedX, rightmostX + minDistance);
        return safeX;
    }

    private void placeSingleGroundObstacle(int xPosition) {
        double groundObstacleType = Math.random();
        
        if(groundObstacleType > 0.50) {
            // Place bush (50% chance of ground obstacles)
            Image bushImg = Math.random() > 0.5 ? bush1Img : bush2Img;
            int yOffset = bushImg.equals(bush1Img) ? 4 : 1;
            Block bush = new Block(xPosition, originalObstacleY + yOffset, 
                                 originalBushWidth, originalObstacleHeight, bushImg, "bush");
            obstacleArray.add(bush);
        } else {
            // Place stone (50% chance of ground obstacles)
            Image stoneImg = Math.random() > 0.5 ? stone1Img : stone2Img;
            int yOffset = stoneImg.equals(stone1Img) ? 1 : -5;
            Block stone = new Block(xPosition, originalObstacleY + yOffset + 1, 
                                  originalStoneWidth, originalObstacleHeight, stoneImg, "stone");
            obstacleArray.add(stone);
        }
    }

    public void paintComponent(Graphics g) {
        super.paintComponent(g);
        
        // Draw simplified background
        drawSimpleBackground(g);
        
        // Always draw particles for magical forest atmosphere
        drawParticles(g);
        
        switch (currentState) {
            case MENU:
                drawMenu(g);
                break;
            case PLAYING:
                drawGame(g);
                break;
            case GAME_OVER:
                drawGameOver(g);
                break;
            case NAME_ENTRY:
                drawGame(g); // Show game state while entering name
                break;
        }
    }

    private void drawSimpleBackground(Graphics g) {
        // 1. Draw sky background (static, fills entire screen)
        if (skyBackground != null) {
            g.drawImage(skyBackground, 0, 0, boardwidth, boardheight, null);
        }
        
        // 2. Draw ground layer 1 (scrolling background ground)
        if (groundLayer1 != null) {
            int layer1Width = groundLayer1.getWidth(null);
            int layer1Height = groundLayer1.getHeight(null);
            
            // Scale to fit screen height
            double layer1Scale = (double)boardheight / layer1Height;
            int scaledLayer1Width = (int)(layer1Width * layer1Scale);
            
            // Draw layer 1 with scrolling
            int offset1 = (int)groundLayer1Offset;
            for (int x = offset1; x < boardwidth + scaledLayer1Width; x += scaledLayer1Width) {
                g.drawImage(groundLayer1, x, 0, scaledLayer1Width, boardheight, null);
            }
        }
        
        // 3. Draw ground layer 2 (scrolling foreground ground)
        if (groundLayer2 != null) {
            int layer2Width = groundLayer2.getWidth(null);
            int layer2Height = groundLayer2.getHeight(null);
            
            // Scale to fit screen height
            double layer2Scale = (double)boardheight / layer2Height;
            int scaledLayer2Width = (int)(layer2Width * layer2Scale);
            
            // Draw layer 2 with scrolling (faster than layer 1)
            int offset2 = (int)groundLayer2Offset;
            for (int x = offset2; x < boardwidth + scaledLayer2Width; x += scaledLayer2Width) {
                g.drawImage(groundLayer2, x, 0, scaledLayer2Width, boardheight, null);
            }
        }
    }

    private void drawParticles(Graphics g) {
        Graphics2D g2d = (Graphics2D) g;
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        
        for (Particle p : particles) {
            int scaledX = (int)(p.x * scaleX);
            int scaledY = (int)(p.y * scaleY);
            int scaledSize = Math.max(1, (int)(p.size * Math.min(scaleX, scaleY)));
            
            g2d.setColor(p.color);
            g2d.fillOval(scaledX, scaledY, scaledSize, scaledSize);
            // Add a slight glow effect
            g2d.setColor(new Color(255, 255, 255, 20));
            g2d.fillOval(scaledX - 1, scaledY - 1, scaledSize + 2, scaledSize + 2);
        }
    }

    private void drawMenu(Graphics g) {
        // Draw title with medieval styling
        g.setColor(new Color(139, 69, 19)); // Saddle brown
        g.setFont(new Font("Serif", Font.BOLD, (int)(48 * Math.min(scaleX, scaleY))));
        String title = "KNIGHT RUNNER";
        FontMetrics fm = g.getFontMetrics();
        int titleX = (boardwidth - fm.stringWidth(title)) / 2;
        g.drawString(title, titleX, (int)(60 * scaleY));
        
        // Draw start instruction
        g.setColor(Color.WHITE);
        g.setFont(new Font("Serif", Font.PLAIN, (int)(24 * Math.min(scaleX, scaleY))));
        String startText = "Press SPACE to Begin Your Quest";
        fm = g.getFontMetrics();
        int startX = (boardwidth - fm.stringWidth(startText)) / 2;
        g.drawString(startText, startX, (int)(100 * scaleY));
        
        // Draw high scores
        g.setColor(new Color(139, 69, 19));
        g.setFont(new Font("Serif", Font.BOLD, (int)(20 * Math.min(scaleX, scaleY))));
        g.drawString("HALL OF FAME", (int)(50 * scaleX), (int)(140 * scaleY));
        
        g.setColor(Color.BLACK);
        g.setFont(new Font("Serif", Font.PLAIN, (int)(16 * Math.min(scaleX, scaleY))));
        for (int i = 0; i < Math.min(5, highScores.size()); i++) {
            HighScoreEntry entry = highScores.get(i);
            String scoreText = (i + 1) + ". " + entry.name + " - " + entry.score;
            g.drawString(scoreText, (int)(50 * scaleX), (int)((160 + i * 20) * scaleY));
        }
        
        // Draw controls
        g.setColor(new Color(139, 69, 19));
        g.setFont(new Font("Serif", Font.PLAIN, (int)(14 * Math.min(scaleX, scaleY))));
        g.drawString("Knight's Arsenal:", (int)((boardwidth - 200 * scaleX)), (int)(140 * scaleY));
        g.setColor(Color.BLACK);
        g.drawString("SPACE/UP - Jump over obstacles", (int)((boardwidth - 200 * scaleX)), (int)(160 * scaleY));
        g.drawString("DOWN - Slide under threats", (int)((boardwidth - 200 * scaleX)), (int)(180 * scaleY));
        g.drawString("ESC - Return to menu", (int)((boardwidth - 200 * scaleX)), (int)(200 * scaleY));
    }

    private void drawGame(Graphics g) {
        // Draw knight with proper animation state and scaling
        int scaledKnightWidth = (int)(knight.width * scaleX);
        int scaledKnightHeight = (int)(knight.height * scaleY);
        int scaledKnightX = (int)(knight.x * scaleX);
        int scaledKnightY = (int)(knight.y * scaleY);
        
        // Adjust size and position for sliding
        if (knightState == KnightState.SLIDING || knightState == KnightState.SLIDING_START || knightState == KnightState.SLIDING_END) {
            int slideHeight = scaledKnightHeight - (int)(30 * scaleY);
            g.drawImage(knight.img, scaledKnightX, scaledKnightY + (int)(30 * scaleY), 
                       scaledKnightWidth, slideHeight, null);
        } else {
            g.drawImage(knight.img, scaledKnightX, scaledKnightY, 
                       scaledKnightWidth, scaledKnightHeight, null);
        }

        // Draw obstacles with proper scaling
        for(int i=0; i<obstacleArray.size(); i++) {
            Block obstacle = obstacleArray.get(i);
            int scaledObstacleX = (int)(obstacle.x * scaleX);
            int scaledObstacleY = (int)(obstacle.y * scaleY);
            int scaledObstacleWidth = (int)(obstacle.width * scaleX);
            int scaledObstacleHeight = (int)(obstacle.height * scaleY);
            
            g.drawImage(obstacle.img, scaledObstacleX, scaledObstacleY, 
                       scaledObstacleWidth, scaledObstacleHeight, null);
        }

        // Draw score with medieval styling
        g.setColor(new Color(139, 69, 19)); // Saddle brown
        g.setFont(new Font("Serif", Font.BOLD, (int)(32 * Math.min(scaleX, scaleY))));
        g.drawString("Score: " + String.valueOf(score), (int)(10 * scaleX), (int)(35 * scaleY));
    }

    private void drawGameOver(Graphics g) {
        // Draw the game (paused state)
        drawGame(g);
        
        // Draw game over overlay with medieval theme
        g.setColor(new Color(0, 0, 0, 180)); // Semi-transparent black
        g.fillRect(0, 0, boardwidth, boardheight);
        
        // Game over text
        g.setColor(new Color(220, 20, 20)); // Dark red
        g.setFont(new Font("Serif", Font.BOLD, (int)(36 * Math.min(scaleX, scaleY))));
        String gameOverText = "QUEST FAILED";
        FontMetrics fm = g.getFontMetrics();
        int gameOverX = (boardwidth - fm.stringWidth(gameOverText)) / 2;
        g.drawString(gameOverText, gameOverX, (int)(80 * scaleY));
        
        // Final score
        g.setColor(Color.WHITE);
        g.setFont(new Font("Serif", Font.PLAIN, (int)(24 * Math.min(scaleX, scaleY))));
        String finalScoreText = "Final Score: " + score;
        fm = g.getFontMetrics();
        int scoreX = (boardwidth - fm.stringWidth(finalScoreText)) / 2;
        g.drawString(finalScoreText, scoreX, (int)(120 * scaleY));
        
        // High score notification (only show if it was actually a new high score)
        if (isCurrentScoreNewHighScore) {
            g.setColor(Color.YELLOW);
            g.setFont(new Font("Serif", Font.BOLD, (int)(18 * Math.min(scaleX, scaleY))));
            String newHighScoreText = "LEGENDARY ACHIEVEMENT!";
            fm = g.getFontMetrics();
            int highScoreX = (boardwidth - fm.stringWidth(newHighScoreText)) / 2;
            g.drawString(newHighScoreText, highScoreX, (int)(150 * scaleY));
        }
        
        // Restart instructions
        g.setColor(Color.WHITE);
        g.setFont(new Font("Serif", Font.PLAIN, (int)(16 * Math.min(scaleX, scaleY))));
        String restartText = "Press SPACE for another quest or ESC to return";
        fm = g.getFontMetrics();
        int restartX = (boardwidth - fm.stringWidth(restartText)) / 2;
        g.drawString(restartText, restartX, (int)(180 * scaleY));
    }

    public void move(){
        if (currentState != GameState.PLAYING || gameOver) return;
        
        // Update ground scrolling (only ground layers move)
        groundLayer1Offset += velocityX * 0.5; // Slower scroll for background layer
        groundLayer2Offset += velocityX * 1.0; // Faster scroll for foreground layer
        
        // Reset offsets when layers have scrolled completely
        if (groundLayer1 != null) {
            int layer1Width = (int)(groundLayer1.getWidth(null) * ((double)boardheight / groundLayer1.getHeight(null)));
            if (groundLayer1Offset <= -layer1Width) {
                groundLayer1Offset = 0;
            }
        }
        
        if (groundLayer2 != null) {
            int layer2Width = (int)(groundLayer2.getWidth(null) * ((double)boardheight / groundLayer2.getHeight(null)));
            if (groundLayer2Offset <= -layer2Width) {
                groundLayer2Offset = 0;
            }
        }
        
        // Update knight animation
        updateKnightAnimation();
        
        //knight physics
        velocityY += gravity;
        knight.y += velocityY;

        if(knight.y > originalKnightY){
            knight.y = originalKnightY;
            velocityY = 0;
        }

        //obstacles (bushes, stones, and birds) - move using original coordinates with different speeds
        for(int i=0; i<obstacleArray.size(); i++) {
            Block obstacle = obstacleArray.get(i);
            
            // Birds move slower for better animation visibility
            if(obstacle.type.equals("bird")) {
                obstacle.x += birdVelocityX;
            } else {
                obstacle.x += velocityX;
            }

            if(collision(knight, obstacle)) {
                endGame();
            }
        }

        //score
        frameCount++;
        if (frameCount % 10 == 0) {
            score++;
        }
    }

   // Enhanced collision detection with much better precision
boolean collision(Block knight, Block obstacle) {
    // Base knight collision box - much tighter to sprite
    int knightCollisionX = knight.x + 20; // Reduced padding from 15 to minimize gaps
    int knightCollisionY = knight.y + 15; // Tighter top padding
    int knightCollisionWidth = knight.width - 40; // Tighter width (was -30)
    int knightCollisionHeight = knight.height - 30; // Tighter height (was -20)
    
    // Fine-tune collision box based on knight state for maximum precision
    switch (knightState) {
        case SLIDING:
        case SLIDING_START:
        case SLIDING_END:
            // Sliding collision box - very precise for ducking under birds
            knightCollisionX += 8; // Slightly forward when sliding
            knightCollisionY += 50; // Much lower collision box
            knightCollisionWidth -= 5; // Slightly narrower
            knightCollisionHeight = 25; // Very short collision box for sliding
            break;
            
        case JUMPING:
        case BETWEEN_JUMP_FALL:
        case FALLING:
            // Jumping collision box - compact for precise air collision
            knightCollisionX += 3;
            knightCollisionY += 5;
            knightCollisionWidth -= 6;
            knightCollisionHeight -= 10;
            break;
            
        case RUNNING:
        default:
            // Running collision box - standard but tight
            knightCollisionX += 5;
            knightCollisionY += 8;
            knightCollisionWidth -= 10;
            knightCollisionHeight -= 15;
            break;
    }
    
    // Obstacle collision boxes - highly optimized per type
    int obstacleCollisionX = obstacle.x;
    int obstacleCollisionY = obstacle.y;
    int obstacleCollisionWidth = obstacle.width;
    int obstacleCollisionHeight = obstacle.height;
    
    // Type-specific collision adjustments for pixel-perfect detection
    switch (obstacle.type) {
        case "bush":
            // Bush collision - account for transparent edges but keep solid detection
            obstacleCollisionX += 6; // Light padding for transparent edges
            obstacleCollisionY += 12; // Skip some top leaves but keep main bush area
            obstacleCollisionWidth -= 12; // Remove minimal side decorations
            obstacleCollisionHeight -= 18; // Keep most of bush height for collision
            break;
            
        case "stone":
            // Stone collision - very tight since stones are solid
            obstacleCollisionX += 8; // Small padding for rough edges
            obstacleCollisionY += 12; // Skip any shadow/ground blend
            obstacleCollisionWidth -= 16; // Tight side collision
            obstacleCollisionHeight -= 18; // Avoid ground shadow
            break;
            
        case "bird":
            // Bird collision - extremely tight for fair gameplay
            obstacleCollisionX += 15; // Focus on bird body, not wing tips
            obstacleCollisionY += 15; // Focus on solid body area
            obstacleCollisionWidth -= 30; // Very narrow, avoid wing animations
            obstacleCollisionHeight -= 25; // Focus on core body, avoid wing flapping
            break;
    }
    
    // Additional micro-adjustments to minimize false positives
    // Create a 2-pixel buffer to prevent collision on barely touching pixels
    int bufferZone = 2;
    
    // Final collision check with buffer
    boolean collision = (knightCollisionX + bufferZone < obstacleCollisionX + obstacleCollisionWidth &&
                        knightCollisionX + knightCollisionWidth > obstacleCollisionX + bufferZone &&
                        knightCollisionY + bufferZone < obstacleCollisionY + obstacleCollisionHeight &&
                        knightCollisionY + knightCollisionHeight > obstacleCollisionY + bufferZone);
    
    // Debug visualization (optional - remove in production)
    // This helps visualize collision boxes during development
    if (false) { // Set to true to enable debug mode
        System.out.println("Knight box: (" + knightCollisionX + "," + knightCollisionY + 
                          ") [" + knightCollisionWidth + "x" + knightCollisionHeight + "]");
        System.out.println("Obstacle box: (" + obstacleCollisionX + "," + obstacleCollisionY + 
                          ") [" + obstacleCollisionWidth + "x" + obstacleCollisionHeight + "]");
        System.out.println("Collision: " + collision);
    }
    
    return collision;
}

    @Override
    public void actionPerformed(ActionEvent e) {
        move();
        repaint();
    }

    @Override
    public void keyPressed(KeyEvent e) {
        switch (currentState) {
            case MENU:
                if (e.getKeyCode() == KeyEvent.VK_SPACE) {
                    startGame();
                }
                break;
                
            case PLAYING:
                // Jump with SPACE or UP arrow
                if(e.getKeyCode() == KeyEvent.VK_SPACE || e.getKeyCode() == KeyEvent.VK_UP){
                   if(knight.y == originalKnightY && !isSliding){
                        velocityY = JUMP_VELOCITY;
                        knightState = KnightState.JUMPING;
                        animationTimer = 0;
                   }
                }
                
                // Slide with DOWN arrow
                if(e.getKeyCode() == KeyEvent.VK_DOWN && knight.y == originalKnightY && !isSliding) {
                    isSliding = true;
                    knightState = KnightState.SLIDING_START;
                    animationTimer = 0;
                }
                
                // Pause/Menu with ESC
                if(e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    returnToMenu();
                }
                break;
                
            case GAME_OVER:
                if (e.getKeyCode() == KeyEvent.VK_SPACE) {
                    startGame(); // Play again
                } else if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    returnToMenu(); // Return to menu
                }
                break;
                
            case NAME_ENTRY:
                // Don't process keys during name entry - handled by dialog
                break;
        }
    }

    @Override
    public void keyTyped(KeyEvent e) {
    }
    
    @Override
    public void keyReleased(KeyEvent e) {
        if (currentState == GameState.PLAYING) { 
            // Stop sliding when DOWN arrow is released
            if(e.getKeyCode() == KeyEvent.VK_DOWN) {
                isSliding = false;
                // State will transition naturally through SLIDING_END in updateKnightAnimation
            }
        }
    }
}