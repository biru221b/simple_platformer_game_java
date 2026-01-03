import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

// Game Window Class
public class SimplePlatformer extends JFrame {
    public SimplePlatformer() {
        setTitle("Interactive Platformer");
        setSize(600, 600);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false);
        setLocationRelativeTo(null); // Center on screen
        add(new GamePanel());
        setVisible(true);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(SimplePlatformer::new);
    }
}

// Game Panel Class
class GamePanel extends JPanel implements ActionListener, KeyListener {
    private Timer timer;
    private Player player;
    private List<Platform> platforms;
    private List<PowerUp> powerUps;
    private List<Enemy> enemies;
    private int score;
    private boolean gameOver;
    private boolean gamePaused;
    private Random random;
    private int scrollY; // To manage screen scrolling
    private Color[] platformColors = {
            new Color(34, 139, 34),  // Green
            new Color(165, 42, 42),  // Brown
            new Color(70, 130, 180), // Steel Blue
            new Color(218, 165, 32)  // Golden Rod
    };

    // Game states
    private enum GameState { MENU, PLAYING, PAUSED, GAME_OVER }
    private GameState currentState;

    // Difficulty settings
    private int difficulty = 1;
    private int maxEnemies = 3;
    private int enemySpawnRate = 10; // Lower is more frequent

    // Flag to check if platforms have been initialized
    private boolean platformsInitialized = false;

    public GamePanel() {
        setFocusable(true);
        addKeyListener(this);
        initGame();

        timer = new Timer(16, this);
        currentState = GameState.MENU;
    }

    private void initGame() {
        player = new Player(250, 300);
        platforms = new ArrayList<>();
        powerUps = new ArrayList<>();
        enemies = new ArrayList<>();
        score = 0;
        gameOver = false;
        gamePaused = false;
        random = new Random();
        scrollY = 0;

        // Delay platform generation until the panel is properly sized
        platformsInitialized = false;
    }

    private void resetGame() {
        initGame(); // Reinitialize the game state
        currentState = GameState.PLAYING; // Set the game state to PLAYING
        timer.start(); // Start the game timer
    }

    private void generateInitialPlatforms() {
        // Base platform
        platforms.add(new Platform(200, 400, 200, 20, PlatformType.NORMAL));

        // Add some initial platforms with adjusted heights and distances
        for (int i = 0; i < 10; i++) {
            generateNewPlatform();
        }
    }

    private void generateNewPlatform() {
        int x = random.nextInt(getWidth() - 100); // Ensure the platform fits within the screen
        int y;

        if (platforms.isEmpty()) {
            y = 400; // Start height for the first platform
        } else {
            // Adjust the height and distance between platforms
            y = platforms.get(platforms.size() - 1).getY() - (80 + random.nextInt(40)); // Vary the height
        }

        // Determine platform type
        PlatformType type;
        int typeRoll = random.nextInt(100);

        if (typeRoll < 70) {
            type = PlatformType.NORMAL;
        } else if (typeRoll < 85) {
            type = PlatformType.BOUNCY;
        } else if (typeRoll < 95) {
            type = PlatformType.MOVING;
        } else {
            type = PlatformType.CRUMBLING;
        }

        // Create platform with random width
        int width = 70 + random.nextInt(100);
        platforms.add(new Platform(x, y, width, 15, type));

        // Occasionally spawn power-ups
        if (random.nextInt(10) == 0) {
            PowerUpType puType = PowerUpType.values()[random.nextInt(PowerUpType.values().length)];
            powerUps.add(new PowerUp(x + width / 2 - 10, y - 30, puType));
        }

        // Occasionally spawn enemies based on difficulty
        if (random.nextInt(enemySpawnRate) < difficulty && enemies.size() < maxEnemies) {
            enemies.add(new Enemy(x + width / 2, y - 30, 30 + random.nextInt(20)));
        }
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        if (currentState != GameState.PLAYING) {
            return;
        }

        // Update player
        player.update(platforms);

        // Check if player fell off the bottom
        if (player.getY() > getHeight() + scrollY) {
            currentState = GameState.GAME_OVER;
            showGameOverPopup();
            return;
        }

        // Update platforms
        Iterator<Platform> platformIterator = platforms.iterator();
        while (platformIterator.hasNext()) {
            Platform platform = platformIterator.next();
            platform.update();

            // Remove platforms that are too far below
            if (platform.getY() > getHeight() + scrollY + 100) {
                platformIterator.remove();
            }
        }

        // Update power-ups and check collisions
        Iterator<PowerUp> powerUpIterator = powerUps.iterator();
        while (powerUpIterator.hasNext()) {
            PowerUp powerUp = powerUpIterator.next();
            if (player.getBounds().intersects(powerUp.getBounds())) {
                player.applyPowerUp(powerUp.getType());
                powerUpIterator.remove();
                score += 50;
            }
        }

        // Update enemies and check collisions
        Iterator<Enemy> enemyIterator = enemies.iterator();
        while (enemyIterator.hasNext()) {
            Enemy enemy = enemyIterator.next();
            enemy.update();

            // Remove enemies that are too far below
            if (enemy.getY() > getHeight() + scrollY + 100) {
                enemyIterator.remove();
                continue;
            }

            // Check for collision with player
            if (player.getBounds().intersects(enemy.getBounds())) {
                if (player.isInvincible()) {
                    // Destroy enemy if player is invincible
                    enemyIterator.remove();
                    score += 100;
                } else if (player.getY() + player.getHeight() - 10 <= enemy.getY()) {
                    // Player jumped on enemy
                    player.bounce();
                    enemyIterator.remove();
                    score += 100;
                } else {
                    // Player hit by enemy
                    currentState = GameState.GAME_OVER;
                    showGameOverPopup();
                    return;
                }
            }
        }

        // Scroll the screen and generate new platforms
        if (player.getY() < 250) {
            int deltaY = 250 - player.getY();
            scrollY += deltaY;
            player.setY(250);

            // Move all objects down
            for (Platform platform : platforms) {
                platform.setY(platform.getY() + deltaY);
            }

            for (PowerUp powerUp : powerUps) {
                powerUp.setY(powerUp.getY() + deltaY);
            }

            for (Enemy enemy : enemies) {
                enemy.setY(enemy.getY() + deltaY);
            }

            // Generate new platforms as needed
            if (platforms.get(platforms.size() - 1).getY() > scrollY) {
                generateNewPlatform();
                score += 10;

                // Increase difficulty every 500 points
                difficulty = 1 + score / 500;
                maxEnemies = 3 + difficulty;
                enemySpawnRate = Math.max(5, 10 - difficulty);
            }
        }

        repaint();
    }

    private void showGameOverPopup() {
        String message = "Game Over! Your score: " + score;
        int option = JOptionPane.showOptionDialog(this, message, "Game Over",
                JOptionPane.YES_NO_OPTION, JOptionPane.INFORMATION_MESSAGE, null,
                new Object[]{"Play Again", "Exit"}, JOptionPane.YES_OPTION);

        if (option == JOptionPane.YES_OPTION) {
            resetGame();
        } else {
            System.exit(0);
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2d = (Graphics2D) g;

        // Enable anti-aliasing
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // Draw gradient background
        GradientPaint gradient = new GradientPaint(
                0, 0, new Color(135, 206, 250),
                0, getHeight(), new Color(65, 105, 225)
        );
        g2d.setPaint(gradient);
        g2d.fillRect(0, 0, getWidth(), getHeight());

        // Initialize platforms if not already done
        if (!platformsInitialized) {
            generateInitialPlatforms();
            platformsInitialized = true;
        }

        switch (currentState) {
            case MENU:
                drawMenu(g2d);
                break;

            case PLAYING:
            case PAUSED:
                // Apply scrolling transformation
                g2d.translate(0, scrollY);

                // Draw platforms
                for (Platform platform : platforms) {
                    platform.draw(g2d, platformColors);
                }

                // Draw power-ups
                for (PowerUp powerUp : powerUps) {
                    powerUp.draw(g2d);
                }

                // Draw enemies
                for (Enemy enemy : enemies) {
                    enemy.draw(g2d);
                }

                // Draw player
                player.draw(g2d);

                // Reset transformation for UI elements
                g2d.translate(0, -scrollY);

                // Draw score and other UI elements
                drawUI(g2d);

                if (currentState == GameState.PAUSED) {
                    drawPauseScreen(g2d);
                }
                break;

            case GAME_OVER:
                drawGameOver(g2d);
                break;
        }
    }

    private void drawMenu(Graphics2D g) {
        g.setColor(new Color(0, 0, 0, 150));
        g.fillRect(0, 0, getWidth(), getHeight());

        g.setColor(Color.WHITE);
        g.setFont(new Font("Arial", Font.BOLD, 36));
        String title = "INTERACTIVE PLATFORMER";
        int titleWidth = g.getFontMetrics().stringWidth(title);
        g.drawString(title, (getWidth() - titleWidth) / 2, 200);

        g.setFont(new Font("Arial", Font.PLAIN, 20));
        String instructions = "Press SPACE to Start";
        int instWidth = g.getFontMetrics().stringWidth(instructions);
        g.drawString(instructions, (getWidth() - instWidth) / 2, 300);

        g.setFont(new Font("Arial", Font.PLAIN, 16));
        String controls = "Controls: Arrow Keys to Move, SPACE to Jump, P to Pause";
        int controlsWidth = g.getFontMetrics().stringWidth(controls);
        g.drawString(controls, (getWidth() - controlsWidth) / 2, 350);
    }

    private void drawUI(Graphics2D g) {
        // Draw score
        g.setColor(new Color(0, 0, 0, 150));
        g.fillRoundRect(10, 10, 150, 30, 10, 10);

        g.setColor(Color.WHITE);
        g.setFont(new Font("Arial", Font.BOLD, 16));
        g.drawString("Score: " + score, 20, 30);

        // Draw active power-ups
        if (player.isInvincible()) {
            g.setColor(new Color(255, 215, 0, 150));
            g.fillRoundRect(170, 10, 150, 30, 10, 10);
            g.setColor(Color.BLACK);
            g.drawString("INVINCIBLE!", 180, 30);
        } else if (player.hasHighJump()) {
            g.setColor(new Color(0, 191, 255, 150));
            g.fillRoundRect(170, 10, 150, 30, 10, 10);
            g.setColor(Color.BLACK);
            g.drawString("HIGH JUMP!", 180, 30);
        }
    }

    private void drawPauseScreen(Graphics2D g) {
        g.setColor(new Color(0, 0, 0, 150));
        g.fillRect(0, 0, getWidth(), getHeight());

        g.setColor(Color.WHITE);
        g.setFont(new Font("Arial", Font.BOLD, 36));
        String text = "PAUSED";
        int textWidth = g.getFontMetrics().stringWidth(text);
        g.drawString(text, (getWidth() - textWidth) / 2, getHeight() / 2);

        g.setFont(new Font("Arial", Font.PLAIN, 20));
        String instructions = "Press P to Resume";
        int instWidth = g.getFontMetrics().stringWidth(instructions);
        g.drawString(instructions, (getWidth() - instWidth) / 2, getHeight() / 2 + 50);
    }

    private void drawGameOver(Graphics2D g) {
        g.setColor(new Color(0, 0, 0, 150));
        g.fillRect(0, 0, getWidth(), getHeight());

        g.setColor(Color.WHITE);
        g.setFont(new Font("Arial", Font.BOLD, 36));
        String text = "GAME OVER";
        int textWidth = g.getFontMetrics().stringWidth(text);
        g.drawString(text, (getWidth() - textWidth) / 2, 200);

        g.setFont(new Font("Arial", Font.BOLD, 24));
        String scoreText = "Final Score: " + score;
        int scoreWidth = g.getFontMetrics().stringWidth(scoreText);
        g.drawString(scoreText, (getWidth() - scoreWidth) / 2, 250);

        g.setFont(new Font("Arial", Font.PLAIN, 20));
        String instructions = "Press SPACE to Play Again";
        int instWidth = g.getFontMetrics().stringWidth(instructions);
        g.drawString(instructions, (getWidth() - instWidth) / 2, 300);
    }

    @Override
    public void keyPressed(KeyEvent e) {
        switch (currentState) {
            case MENU:
                if (e.getKeyCode() == KeyEvent.VK_SPACE) {
                    currentState = GameState.PLAYING;
                    timer.start();
                }
                break;

            case PLAYING:
                if (e.getKeyCode() == KeyEvent.VK_LEFT) player.moveLeft();
                if (e.getKeyCode() == KeyEvent.VK_RIGHT) player.moveRight();
                if (e.getKeyCode() == KeyEvent.VK_SPACE) player.jump();
                if (e.getKeyCode() == KeyEvent.VK_P) {
                    currentState = GameState.PAUSED;
                    timer.stop();
                }
                break;

            case PAUSED:
                if (e.getKeyCode() == KeyEvent.VK_P) {
                    currentState = GameState.PLAYING;
                    timer.start();
                }
                break;

            case GAME_OVER:
                if (e.getKeyCode() == KeyEvent.VK_SPACE) {
                    resetGame();
                }
                break;
        }
    }

    @Override
    public void keyReleased(KeyEvent e) {
        if (currentState == GameState.PLAYING) {
            if (e.getKeyCode() == KeyEvent.VK_LEFT || e.getKeyCode() == KeyEvent.VK_RIGHT) {
                player.stopMoving();
            }
        }
    }

    @Override
    public void keyTyped(KeyEvent e) {}
}

// Platform types
enum PlatformType {
    NORMAL,    // Standard platform
    BOUNCY,    // Gives player extra bounce
    MOVING,    // Moves horizontally
    CRUMBLING  // Disappears after player touches it
}

// Platform Class
class Platform {
    private int x, y, width, height;
    private PlatformType type;
    private boolean crumbling;
    private int crumbleTimer;
    private int moveDirection;
    private int moveSpeed;
    private int originalX;
    private int moveRange;

    public Platform(int x, int y, int width, int height, PlatformType type) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.type = type;
        this.crumbling = false;
        this.crumbleTimer = 30;

        // For moving platforms
        this.moveDirection = 1;
        this.moveSpeed = 2;
        this.originalX = x;
        this.moveRange = 100;
    }

    public void update() {
        if (type == PlatformType.MOVING) {
            x += moveSpeed * moveDirection;

            // Change direction when reaching the range limit
            if (x > originalX + moveRange || x < originalX - moveRange) {
                moveDirection *= -1;
            }
        }

        if (crumbling) {
            crumbleTimer--;
        }
    }

    public void startCrumbling() {
        if (type == PlatformType.CRUMBLING) {
            crumbling = true;
        }
    }

    public boolean isCrumbled() {
        return crumbling && crumbleTimer <= 0;
    }

    public Rectangle getBounds() {
        return new Rectangle(x, y, width, height);
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public void setY(int y) {
        this.y = y;
    }

    public PlatformType getType() {
        return type;
    }

    public void draw(Graphics2D g, Color[] colors) {
        // Choose color based on platform type
        switch (type) {
            case NORMAL:
                g.setColor(colors[0]);
                break;
            case BOUNCY:
                g.setColor(colors[1]);
                break;
            case MOVING:
                g.setColor(colors[2]);
                break;
            case CRUMBLING:
                g.setColor(colors[3]);
                break;
        }

        // If crumbling, make it flash
        if (crumbling) {
            if (crumbleTimer % 5 < 3) {
                g.setColor(Color.RED);
            }
            // Make platform smaller as it crumbles
            int shrink = (30 - crumbleTimer) / 2;
            g.fillRoundRect(x + shrink, y, width - shrink * 2, height, 10, 10);
        } else {
            g.fillRoundRect(x, y, width, height, 10, 10);
        }

        // Add visual indicators for special platforms
        if (type == PlatformType.BOUNCY) {
            g.setColor(new Color(255, 255, 255, 150));
            g.fillRoundRect(x + 5, y - 3, width - 10, 3, 3, 3);
        } else if (type == PlatformType.MOVING) {
            g.setColor(new Color(255, 255, 255, 150));
            g.fillOval(x + width / 2 - 3, y + height / 2 - 3, 6, 6);
        }
    }
}

// Power-up types
enum PowerUpType {
    INVINCIBILITY,
    HIGH_JUMP,
    EXTRA_POINTS
}

// Power-up Class
class PowerUp {
    private int x, y;
    private PowerUpType type;
    private final int SIZE = 20;

    public PowerUp(int x, int y, PowerUpType type) {
        this.x = x;
        this.y = y;
        this.type = type;
    }

    public Rectangle getBounds() {
        return new Rectangle(x, y, SIZE, SIZE);
    }

    public PowerUpType getType() {
        return type;
    }

    public int getY() {
        return y;
    }

    public void setY(int y) {
        this.y = y;
    }

    public void draw(Graphics2D g) {
        switch (type) {
            case INVINCIBILITY:
                g.setColor(Color.YELLOW);
                g.fillOval(x, y, SIZE, SIZE);
                g.setColor(Color.ORANGE);
                g.drawOval(x, y, SIZE, SIZE);
                break;

            case HIGH_JUMP:
                g.setColor(Color.CYAN);
                g.fillOval(x, y, SIZE, SIZE);
                g.setColor(Color.BLUE);
                g.drawOval(x, y, SIZE, SIZE);
                // Draw up arrow
                g.drawLine(x + SIZE / 2, y + 3, x + SIZE / 2, y + SIZE - 3);
                g.drawLine(x + SIZE / 2, y + 3, x + SIZE / 2 - 3, y + 6);
                g.drawLine(x + SIZE / 2, y + 3, x + SIZE / 2 + 3, y + 6);
                break;

            case EXTRA_POINTS:
                g.setColor(Color.GREEN);
                g.fillOval(x, y, SIZE, SIZE);
                g.setColor(Color.DARK_GRAY);
                g.drawOval(x, y, SIZE, SIZE);
                // Draw $ symbol
                g.drawLine(x + SIZE / 2, y + 4, x + SIZE / 2, y + SIZE - 4);
                g.drawLine(x + SIZE / 2 - 3, y + 6, x + SIZE / 2 + 3, y + 6);
                g.drawLine(x + SIZE / 2 - 3, y + SIZE - 6, x + SIZE / 2 + 3, y + SIZE - 6);
                break;
        }
    }
}

// Enemy Class
class Enemy {
    private int x, y;
    private int width, height;
    private int moveDirection;
    private int moveSpeed;

    public Enemy(int x, int y, int size) {
        this.x = x;
        this.y = y;
        this.width = size;
        this.height = size;
        this.moveDirection = Math.random() > 0.5 ? 1 : -1;
        this.moveSpeed = 2;
    }

    public void update() {
        x += moveSpeed * moveDirection;

        // Change direction at screen edges
        if (x < 0 || x > 600 - width) {
            moveDirection *= -1;
        }
    }

    public Rectangle getBounds() {
        return new Rectangle(x, y, width, height);
    }

    public int getY() {
        return y;
    }

    public void setY(int y) {
        this.y = y;
    }

    public void draw(Graphics2D g) {
        // Enemy body
        g.setColor(new Color(255, 0, 0));
        g.fillRoundRect(x, y, width, height, 10, 10);

        // Enemy eyes
        g.setColor(Color.WHITE);
        g.fillOval(x + width / 4 - 5, y + height / 3 - 5, 10, 10);
        g.fillOval(x + 3 * width / 4 - 5, y + height / 3 - 5, 10, 10);

        // Enemy pupils
        g.setColor(Color.BLACK);
        int pupilOffset = moveDirection > 0 ? 2 : -2;
        g.fillOval(x + width / 4 - 2 + pupilOffset, y + height / 3 - 2, 4, 4);
        g.fillOval(x + 3 * width / 4 - 2 + pupilOffset, y + height / 3 - 2, 4, 4);

        // Enemy mouth
        g.drawArc(x + width / 4, y + height / 2, width / 2, height / 4, 0, 180);
    }
}

// Player Class
class Player {
    private int x, y, width, height;
    private int xVelocity = 0;
    private int yVelocity = 0;
    private final int GRAVITY = 1;
    private int jumpStrength = -15;
    private boolean onGround;
    private boolean facingRight = true;

    // Power-up states
    private boolean invincible = false;
    private boolean highJump = false;
    private int powerUpTimer = 0;

    public Player(int x, int y) {
        this.x = x;
        this.y = y;
        this.width = 40;
        this.height = 50;
        this.onGround = false;
    }

    public void update(List<Platform> platforms) {
        onGround = false;

        // Apply gravity
        yVelocity += GRAVITY;

        // Apply horizontal movement
        x += xVelocity;

        // Apply vertical movement
        y += yVelocity;

        // Check platform collisions
        Rectangle playerBounds = getBounds();
        for (Platform platform : platforms) {
            if (platform.isCrumbled()) {
                continue; // Skip crumbled platforms
            }

            Rectangle platformBounds = platform.getBounds();
            if (playerBounds.intersects(platformBounds)) {
                // Check if landing on top of platform
                if (y + height - 10 <= platform.getY() && yVelocity > 0) {
                    y = platform.getY() - height;

                    // Handle different platform types
                    switch (platform.getType()) {
                        case NORMAL:
                            yVelocity = 0;
                            break;

                        case BOUNCY:
                            yVelocity = -20; // Extra bounce
                            break;

                        case MOVING:
                            yVelocity = 0;
                            // Move with the platform
                            x += platform.getX() - platformBounds.x;
                            break;

                        case CRUMBLING:
                            yVelocity = 0;
                            platform.startCrumbling();
                            break;
                    }

                    onGround = true;
                    break;
                }
            }
        }

        // Screen boundaries
        if (x < 0) x = 0;
        if (x > 600 - width) x = 600 - width;

        // Update power-up timers
        if (invincible || highJump) {
            powerUpTimer--;
            if (powerUpTimer <= 0) {
                invincible = false;
                highJump = false;
                jumpStrength = -15; // Reset jump strength
            }
        }
    }

    public void moveLeft() {
        xVelocity = -5;
        facingRight = false;
    }

    public void moveRight() {
        xVelocity = 5;
        facingRight = true;
    }

    public void stopMoving() {
        xVelocity = 0;
    }

    public void jump() {
        if (onGround) {
            yVelocity = jumpStrength;
        }
    }

    public void bounce() {
        yVelocity = -15;
    }

    public void applyPowerUp(PowerUpType type) {
        powerUpTimer = 300; // 5 seconds at 60 FPS

        switch (type) {
            case INVINCIBILITY:
                invincible = true;
                break;

            case HIGH_JUMP:
                highJump = true;
                jumpStrength = -25; // Higher jump
                break;

            case EXTRA_POINTS:
                // No timer needed, just a one-time bonus
                powerUpTimer = 0;
                break;
        }
    }

    public int getY() {
        return y;
    }

    public int getHeight() {
        return height;
    }

    public void setY(int y) {
        this.y = y;
    }

    public boolean isInvincible() {
        return invincible;
    }

    public boolean hasHighJump() {
        return highJump;
    }

    public Rectangle getBounds() {
        return new Rectangle(x, y, width, height);
    }

    public void draw(Graphics2D g) {
        // Draw player with animation based on movement

        // Body
        if (invincible) {
            // Gold glow for invincibility
            g.setColor(new Color(255, 215, 0, 128));
            g.fillOval(x - 5, y - 5, width + 10, height + 10);
        }

        if (highJump) {
            // Blue trail for high jump
            g.setColor(new Color(0, 191, 255, 128));
            g.fillOval(x - 5, y + height / 2, width + 10, height / 2);
        }

        // Main body
        g.setColor(Color.ORANGE);
        g.fillRoundRect(x, y, width, height, 10, 10);

        // Eyes
        g.setColor(Color.WHITE);
        int eyeOffset = facingRight ? 5 : -5;
        g.fillOval(x + width / 2 - 10 + eyeOffset, y + height / 4, 10, 10);
        g.fillOval(x + width / 2 + eyeOffset, y + height / 4, 10, 10);

        // Pupils
        g.setColor(Color.BLACK);
        g.fillOval(x + width / 2 - 7 + eyeOffset, y + height / 4 + 3, 4, 4);
        g.fillOval(x + width / 2 + 3 + eyeOffset, y + height / 4 + 3, 4, 4);

        // Mouth
        g.setColor(Color.BLACK);
        if (yVelocity < 0) {
            // Surprised mouth when jumping
            g.fillOval(x + width / 2 - 5, y + height / 2, 10, 10);
        } else {
            // Smile
            g.drawArc(x + width / 4, y + height / 2, width / 2, height / 4, 0, -180);
        }

        // Legs
        g.setColor(Color.BLACK);
        int legOffset = 0;
        if (xVelocity != 0) {
            // Animate legs when moving
            legOffset = (int) (Math.sin(System.currentTimeMillis() / 100.0) * 5);
        }
        g.fillRect(x + 10, y + height - 15, 8, 15 + legOffset);
        g.fillRect(x + width - 18, y + height - 15, 8, 15 - legOffset);

        // Arms
        int armOffset = 0;
        if (yVelocity < 0) {
            // Arms up when jumping
            armOffset = -5;
        }
        g.drawLine(x, y + height / 2 + armOffset, x + 10, y + height / 3);
        g.drawLine(x + width, y + height / 2 + armOffset, x + width - 10, y + height / 3);
    }
}