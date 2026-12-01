import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.util.*;
import javax.sound.sampled.*;
import java.text.SimpleDateFormat;
import java.util.List;

import javax.swing.Timer;

// ==========================================
// TOP-LEVEL MAIN CLASS
// ==========================================
public class MathCoach extends JFrame {
    public MathCoach() {
        setTitle("Math Coach");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false);

        SettingsRepository repository = new SettingsRepository();
        GameModel model = new GameModel(repository);
        GameController controller = new GameController(model);
        GameView view = new GameView(model, controller);

        add(view);
        pack();
        setLocationRelativeTo(null);
        // Konami code
        installKonamiCode(this, "sprites/William Dafoe funny img.jpg", 4000);

        
        controller.startGameLoop(view);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new MathCoach().setVisible(true));
    }
    private void installKonamiCode(JFrame parentFrame, String imagePath, int durationMs) {
        final int[] konamiCode = {
            KeyEvent.VK_UP, KeyEvent.VK_UP,
            KeyEvent.VK_DOWN, KeyEvent.VK_DOWN,
            KeyEvent.VK_LEFT, KeyEvent.VK_RIGHT,
            KeyEvent.VK_LEFT, KeyEvent.VK_RIGHT,
            KeyEvent.VK_B, KeyEvent.VK_A
        };
        final List<Integer> history = new ArrayList<>();

        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(new KeyEventDispatcher() {
            private JDialog activePopup = null;
            private Timer hideTimer = null;

            @Override
            public boolean dispatchKeyEvent(KeyEvent e) {
                if (e.getID() != KeyEvent.KEY_PRESSED) {
                    return false;
                }

                if (activePopup != null && activePopup.isVisible() && e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    closePopup();
                    return true;
                }

                history.add(e.getKeyCode());
                if (history.size() > konamiCode.length) {
                    history.remove(0);
                }

                if (history.size() == konamiCode.length) {
                    boolean matched = true;
                    for (int i = 0; i < konamiCode.length; i++) {
                        if (history.get(i) != konamiCode[i]) {
                            matched = false;
                            break;
                        }
                    }

                    if (matched) {
                        history.clear();
                        showSecretImagePopup(parentFrame, imagePath, durationMs);
                    }
                }

                return false;
            }

            private void showSecretImagePopup(JFrame owner, String path, int duration) {
                ImageIcon rawIcon = new ImageIcon(path);
                if (rawIcon.getIconWidth() <= 0 || rawIcon.getIconHeight() <= 0) {
                    return;
                }
                Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
                int w = (int) (screenSize.width * 0.44);  // Adjust width  here
                int h = (int) (screenSize.height * 0.55); // Adjust height  here
                Image scaledImg = rawIcon.getImage().getScaledInstance(w, h, Image.SCALE_SMOOTH);

                if (activePopup == null) {
                    activePopup = new JDialog(owner, false);
                    activePopup.setUndecorated(true);
                    activePopup.setBackground(new Color(0, 0, 0, 0));
                    JLabel label = new JLabel(new ImageIcon(scaledImg), SwingConstants.CENTER);
                    label.setOpaque(false);
                    activePopup.add(label);
                } else {
                    activePopup.getContentPane().removeAll();
                    JLabel label = new JLabel(new ImageIcon(scaledImg), SwingConstants.CENTER);
                    label.setOpaque(false);
                    activePopup.add(label);
                }

                activePopup.pack();
                activePopup.setLocationRelativeTo(owner);
                activePopup.setVisible(true);

                if (hideTimer != null && hideTimer.isRunning()) {
                    hideTimer.stop();
                }
                hideTimer = new Timer(duration, evt -> closePopup());
                hideTimer.setRepeats(false);
                hideTimer.start();
            }

            private void closePopup() {
                if (hideTimer != null) {
                    hideTimer.stop();
                }
                if (activePopup != null) {
                    activePopup.setVisible(false);
                }
            }
        });
    }
}

// ==========================================
// SETTINGS REPOSITORY (File I/O for .ini)
// ==========================================
class SettingsRepository {
    private Properties props = new Properties();
    private final String FILE_NAME = "mathcoach_config.ini";

    public SettingsRepository() {
        loadSettings();
    }

    public void loadSettings() {
        try (FileInputStream in = new FileInputStream(FILE_NAME)) {
            props.load(in);
        } catch (IOException e) {
            saveDefaultSettings();
        }
    }

    public void saveDefaultSettings() {
        props.setProperty("Difficulty", "1");
        props.setProperty("GateSpeed", "2.0");
        props.setProperty("AvatarID", "1");
        props.setProperty("QuestionLimit", "0"); 
        props.setProperty("TimeLimit", "0"); 
        props.setProperty("HighScore", "0");
        props.setProperty("AnswerCount", "4");
        props.setProperty("MusicTrack", "1");
        props.setProperty("MusicVolume", "100");
        saveSettings();
    }

    public void saveSettings() {
        try (FileOutputStream out = new FileOutputStream(FILE_NAME)) {
            props.store(out, "Math Coach Configuration & Logs");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void logPerformance(int score, int correct, int incorrect) {
        String timestamp = new SimpleDateFormat("yyyy.MM.dd.HH.mm.ss").format(new Date());
        props.setProperty("Log_" + timestamp, "Score:" + score + ", Correct:" + correct + ", Incorrect:" + incorrect);
        
        int highScore = Integer.parseInt(props.getProperty("HighScore", "0"));
        if (score > highScore) {
            props.setProperty("HighScore", String.valueOf(score));
        }
        saveSettings();
    }

    public int getInt(String key, int def) { return Integer.parseInt(props.getProperty(key, String.valueOf(def))); }
    public double getDouble(String key, double def) { return Double.parseDouble(props.getProperty(key, String.valueOf(def))); }
    public void setProperty(String key, String value) { props.setProperty(key, value); }
}

// ==========================================
// ENTITIES & ENGINE
// ==========================================
class PlayerEntity {
    public int lane = 0;
    public int avatarId;
    public double visualY;
    public double visualX = 50;
    public boolean movingLeft = false;
    public boolean movingRight = false;
    public double horizontalTilt = 0.0;
    public int animationDirection = 0;
    public int animationFrame = 0;
    public int animationTick = 0;

    public double startY = 150;
    public double targetY = 150;
    public double transitionProgress = 1.0;

    public PlayerEntity(int avatarId) {
        this.avatarId = avatarId;
        this.visualY = 150;
    }
}

class MathQuestion {
    public String equation;
    public int correctAnswer;
    public int difficulty;
}

class AnswerGate {
    public int answer;
    public boolean isCorrect;
    public int lane;
}

class GameSession {
    public int score = 0;
    public int streak = 0;
    public int correctCount = 0;
    public int incorrectCount = 0;
    public int questionsAsked = 0;
    public long startTime;
    public boolean isActive = false;
    public int questionLimit;
    public int timeLimitSeconds;
}

class Engine {
    private Random rand = new Random();

    public MathQuestion generateQuestion(int difficulty) {
        MathQuestion q = new MathQuestion();
        q.difficulty = difficulty;
        int type = rand.nextInt(2);
        
        switch (difficulty) {
            case 1: 
                if (type == 0) {
                    int a = rand.nextInt(15) + 1;
                    int b = rand.nextInt(15) + 1;
                    q.equation = a + " + " + b;
                    q.correctAnswer = a + b;
                } else {
                    int a = rand.nextInt(15) + 10;
                    int b = rand.nextInt(10) + 1;
                    q.equation = a + " - " + b;
                    q.correctAnswer = a - b;
                }
                break;
            case 2: 
                if (type == 0) {
                    int a = rand.nextInt(12) + 1;
                    int b = rand.nextInt(12) + 1;
                    q.equation = a + " * " + b;
                    q.correctAnswer = a * b;
                } else {
                    int ans = rand.nextInt(12) + 1;
                    int b = rand.nextInt(12) + 1;
                    int a = ans * b;
                    q.equation = a + " / " + b;
                    q.correctAnswer = ans;
                }
                break;
            case 3: 
                int aMod = rand.nextInt(40) + 10;
                int bMod = rand.nextInt(8) + 2;
                q.equation = aMod + " % " + bMod;
                q.correctAnswer = aMod % bMod;
                break;
            case 4: 
                int baseExp = rand.nextInt(8) + 2; 
                int exp = rand.nextInt(3) + 2;     
                if (baseExp > 5 && exp > 2) exp = 2; 
                q.equation = baseExp + "^" + exp;
                q.correctAnswer = (int) Math.pow(baseExp, exp);
                break;
            case 5: 
                int baseLog = rand.nextInt(4) + 2; 
                int ansLog = rand.nextInt(4) + 1;  
                int val = (int) Math.pow(baseLog, ansLog);
                q.equation = "log" + baseLog + "(" + val + ")";
                q.correctAnswer = ansLog;
                break;
        }
        return q;
    }

    public AnswerGate[] generateGates(MathQuestion q, int answerCount) {
        answerCount = Math.max(2, Math.min(4, answerCount));

        AnswerGate[] gates = new AnswerGate[answerCount];
        ArrayList<Integer> answers = new ArrayList<>();
        answers.add(q.correctAnswer);

        while (answers.size() < answerCount) {
            int offset = rand.nextInt(11) - 5;
            if (offset == 0) continue;

            int wrong = q.correctAnswer + offset;

            if (wrong >= 0 && !answers.contains(wrong)) {
                answers.add(wrong);
            }
        }

        Collections.shuffle(answers);

        for (int i = 0; i < answerCount; i++) {
            gates[i] = new AnswerGate();
            gates[i].answer = answers.get(i);
            gates[i].isCorrect = (answers.get(i) == q.correctAnswer);
            gates[i].lane = i;
        }

        return gates;
    }

}

// ==========================================
// MODEL
// ==========================================
enum GameState { START_MENU, SETTINGS, PLAYING, EXIT_CONFIRM }

class GameModel {
    public SettingsRepository repo;
    public Engine engine;
    public GameSession session;
    public PlayerEntity player;
    
    public GameState state = GameState.START_MENU;
    public int menuSelection = 0; 
    
    public MathQuestion currentQuestion;
    public AnswerGate[] currentGates;
    public double gateX;
    
    public final int PLAYER_X = 50;
    
    public final int PLAY_TOP = 100;
    public final int PLAY_HEIGHT = 450;

    public int getLaneY(int lane) {
        int count = currentGates.length;
        return PLAY_TOP + (int)((lane + 0.5) * PLAY_HEIGHT / count);
    }

    public int getBarrierY(int barrier) {
        int count = currentGates.length;
        return PLAY_TOP + (int)(barrier * PLAY_HEIGHT / (double)count);
    }


    public int difficulty;
    public double gateSpeed;
    public int answerCount;
    public int avatarId;
    public int qLimit;
    public int tLimit;
    public int musicTrack;
    public int musicVolume;

    public GameModel(SettingsRepository repo) {
        this.repo = repo;
        this.engine = new Engine();
        loadSettingsFromRepo();
    }

    public void loadSettingsFromRepo() {
        difficulty = repo.getInt("Difficulty", 1);
        gateSpeed = repo.getDouble("GateSpeed", 2.0);
        avatarId = repo.getInt("AvatarID", 1);
        qLimit = repo.getInt("QuestionLimit", 0);
        tLimit = repo.getInt("TimeLimit", 0);
        answerCount = Math.max(2, Math.min(4, repo.getInt("AnswerCount", 4)));
        musicTrack = Math.max(1, Math.min(8, repo.getInt("MusicTrack", 1)));
        musicVolume = Math.max(0, Math.min(100, repo.getInt("MusicVolume", 100)));
    }

    public void saveSettingsToRepo() {
        repo.setProperty("Difficulty", String.valueOf(difficulty));
        repo.setProperty("GateSpeed", String.valueOf(gateSpeed));
        repo.setProperty("AvatarID", String.valueOf(avatarId));
        repo.setProperty("QuestionLimit", String.valueOf(qLimit));
        repo.setProperty("TimeLimit", String.valueOf(tLimit));
        repo.setProperty("AnswerCount", String.valueOf(answerCount));
        repo.setProperty("MusicTrack", String.valueOf(musicTrack));
        repo.setProperty("MusicVolume", String.valueOf(musicVolume));
        repo.saveSettings();
    }

    public void startSession() {
        session = new GameSession();
        session.questionLimit = qLimit;
        session.timeLimitSeconds = tLimit;
        session.startTime = System.currentTimeMillis();
        session.isActive = true;
        
        player = new PlayerEntity(avatarId);
        prepareNextQuestion();
        player.lane = 0;
        player.visualY = getLaneY(0);
        player.startY = player.visualY;
        player.targetY = player.visualY;
        player.transitionProgress = 1.0;
        state = GameState.PLAYING;
    }

    
    public void prepareNextQuestion() {
        session.questionsAsked++;
        currentQuestion = engine.generateQuestion(difficulty);
        currentGates = engine.generateGates(currentQuestion, answerCount);
        gateX = 800;
    }


    public void evaluatePassage() {
        AnswerGate chosen = currentGates[player.lane];
        if (chosen.isCorrect) {
            session.score += 10 * difficulty;
            session.streak++;
            session.correctCount++;
        } else {
            session.streak = 0;
            session.incorrectCount++;
        }
        
        if (qLimit > 0 && session.questionsAsked >= qLimit) {
            endSession();
        } else {
            prepareNextQuestion();
        }
    }

    public void endSession() {
        session.isActive = false;
        repo.logPerformance(session.score, session.correctCount, session.incorrectCount);
        state = GameState.START_MENU;
        menuSelection = 0;
    }
}

// ==========================================
// CONTROLLER
// ==========================================
class GameController extends KeyAdapter {
    private GameModel model;
    private Clip bgMusic;

    public GameController(GameModel model) {
        this.model = model;
    }

    //Stops and releases the currently loaded music track
    private synchronized void stopMusic() {
        if (bgMusic != null) {
            bgMusic.stop();
            bgMusic.close();
            bgMusic = null;
        }
    }

    //Loads the selected track and repeats it continuously
    private synchronized void playMusic() {
        stopMusic();
        if (model.musicVolume == 0) return;

        File audioFile = new File("music/Learning Song " + model.musicTrack + ".wav");
        try (AudioInputStream audioStream = AudioSystem.getAudioInputStream(audioFile)) {
            bgMusic = AudioSystem.getClip();
            bgMusic.open(audioStream);
            applyMusicVolume();
            bgMusic.loop(Clip.LOOP_CONTINUOUSLY);
        } catch (Exception e) {
            stopMusic();
            System.out.println("Error loading audio: " + e.getMessage());
        }
    }

    //Converts the volume percentage to the gain control's decibel scale
    private synchronized void applyMusicVolume() {
        if (bgMusic == null) return;
        if (bgMusic.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
            FloatControl gain = (FloatControl) bgMusic.getControl(FloatControl.Type.MASTER_GAIN);
            float decibels = (float)(20.0 * Math.log10(Math.max(1, model.musicVolume) / 100.0));
            gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), decibels)));
        }
    }

    //Updates the preview without restarting the track when possible
    private synchronized void previewVolume() {
        if (model.musicVolume == 0) stopMusic();
        else if (bgMusic == null) playMusic();
        else applyMusicVolume();
    }

    @Override
    public void keyPressed(KeyEvent e) {
        int key = e.getKeyCode();

        if (model.state == GameState.START_MENU) {
            if (key == KeyEvent.VK_UP) model.menuSelection = Math.max(0, model.menuSelection - 1);
            if (key == KeyEvent.VK_DOWN) model.menuSelection = Math.min(2, model.menuSelection + 1);
            if (key == KeyEvent.VK_ENTER) {
                if (model.menuSelection == 0) {
                    playMusic();
                    model.startSession();
                }
                else if (model.menuSelection == 1) { model.state = GameState.SETTINGS; model.menuSelection = 0; }
                else if (model.menuSelection == 2) System.exit(0);
            }
        } 
        else if (model.state == GameState.SETTINGS) {
            if (key == KeyEvent.VK_UP) model.menuSelection = Math.max(0, model.menuSelection - 1);
            if (key == KeyEvent.VK_DOWN) model.menuSelection = Math.min(8, model.menuSelection + 1);
            
            if (key == KeyEvent.VK_LEFT || key == KeyEvent.VK_RIGHT) {
                int mod = (key == KeyEvent.VK_RIGHT) ? 1 : -1;
                if (model.menuSelection == 0) model.difficulty = Math.max(1, Math.min(5, model.difficulty + mod));
                if (model.menuSelection == 1) model.gateSpeed = Math.max(1.0, Math.min(10.0, model.gateSpeed + (mod * 0.5)));
                if (model.menuSelection == 2) model.avatarId = Math.max(1, Math.min(10, model.avatarId + mod));
                if (model.menuSelection == 3) model.qLimit = Math.max(0, model.qLimit + (mod * 5));
                if (model.menuSelection == 4) model.tLimit = Math.max(0, model.tLimit + (mod * 30));
                if (model.menuSelection == 5) model.answerCount = Math.max(2, Math.min(4, model.answerCount + mod));
                if (model.menuSelection == 6) {
                    int previousTrack = model.musicTrack;
                    model.musicTrack = Math.max(1, Math.min(8, model.musicTrack + mod));
                    if (previousTrack != model.musicTrack || bgMusic == null) playMusic();
                }
                if (model.menuSelection == 7) {
                    model.musicVolume = Math.max(0, Math.min(100, model.musicVolume + mod * 10));
                    previewVolume();
                }
            }
            
            if (key == KeyEvent.VK_ENTER && model.menuSelection == 8) {
                stopMusic();
                model.saveSettingsToRepo();
                model.state = GameState.START_MENU;
                model.menuSelection = 1;
            }
        } 
        else if (model.state == GameState.PLAYING) {
            if (key == KeyEvent.VK_UP && model.player.lane > 0) {
                model.player.lane--;
                model.player.startY = model.player.visualY;
                model.player.targetY = model.getLaneY(model.player.lane);
                model.player.transitionProgress = 0.0;
                model.player.animationDirection = -1;
                model.player.animationFrame = 0;
                model.player.animationTick = 0;
            }

            if (key == KeyEvent.VK_DOWN && model.player.lane < model.currentGates.length - 1) {
                model.player.lane++;
                model.player.startY = model.player.visualY;
                model.player.targetY = model.getLaneY(model.player.lane);
                model.player.transitionProgress = 0.0;
                model.player.animationDirection = 1;
                model.player.animationFrame = 0;
                model.player.animationTick = 0;
            }

            if (key == KeyEvent.VK_LEFT) {
                model.player.movingLeft = true;
            }

            if (key == KeyEvent.VK_RIGHT) {
                model.player.movingRight = true;
            }

            if (key == KeyEvent.VK_ESCAPE) {
                model.state = GameState.EXIT_CONFIRM;
                model.menuSelection = 1; 
            }
        } 
        else if (model.state == GameState.EXIT_CONFIRM) {
            if (key == KeyEvent.VK_LEFT || key == KeyEvent.VK_RIGHT) {
                model.menuSelection = (model.menuSelection == 0) ? 1 : 0;
            }
            if (key == KeyEvent.VK_ENTER) {
                if (model.menuSelection == 0) {
                    stopMusic();
                    model.endSession();
                } else {
                    model.state = GameState.PLAYING; 
                }
            }
        }
    }

    @Override
    public void keyReleased(KeyEvent e) {
        if (model.player == null) return;

        if (e.getKeyCode() == KeyEvent.VK_LEFT) {
            model.player.movingLeft = false;
        }

        if (e.getKeyCode() == KeyEvent.VK_RIGHT) {
            model.player.movingRight = false;
        }
    }

    public void startGameLoop(JPanel view) {
        Thread loop = new Thread(() -> {
            final int FPS = 60;
            final long targetTime = 1000 / FPS;
            while (true) {
                long startTime = System.currentTimeMillis();
                updateGame();
                view.repaint();
                long elapsedTime = System.currentTimeMillis() - startTime;
                long sleepTime = targetTime - elapsedTime;
                if (sleepTime > 0) {
                    try { Thread.sleep(sleepTime); } catch (Exception e) {}
                }
            }
        });
        loop.start();
    }

    private void updateGame() {
        if (model.state != GameState.PLAYING) return;

        //Moves the player horizontally while the arrow keys are held
        double horizontalSpeed = 5.0;

        if (model.player.movingLeft) {
            model.player.visualX -= horizontalSpeed;
        }

        if (model.player.movingRight) {
            model.player.visualX += horizontalSpeed;
        }

        //Determines the target tilt based on horizontal movement
        double targetTilt = 0.0;

        if (model.player.movingLeft) {
            targetTilt -= 0.30;
        }

        if (model.player.movingRight) {
            targetTilt += 0.20;
        }

        //Smoothly transitions between tilt angles
        model.player.horizontalTilt += (targetTilt - model.player.horizontalTilt) * 0.12;

        //Prevents the player from leaving the screen
        model.player.visualX = Math.max(0, Math.min(300, model.player.visualX));

        model.player.animationTick++;

        if (model.player.animationTick >= 8) {
            model.player.animationTick = 0;
            model.player.animationFrame = (model.player.animationFrame + 1) % 2;
        }

        if (model.player.transitionProgress < 1.0) {
            model.player.transitionProgress = Math.min(1.0, model.player.transitionProgress + 0.06);

            double t = model.player.transitionProgress;
            double easedT = t * t * (3.0 - 2.0 * t);

            double tilt = Math.sin(t * Math.PI) * 0.14;

            if (model.player.animationDirection == 1) {
                tilt = -tilt;
            }

            model.player.visualY = model.player.startY +
                (model.player.targetY - model.player.startY) * easedT;

            if (model.player.transitionProgress >= 1.0) {
                model.player.visualY = model.player.targetY;
                model.player.animationDirection = 0;
            }
        }

        if (model.session.timeLimitSeconds > 0) {
            long elapsedSecs = (System.currentTimeMillis() - model.session.startTime) / 1000;
            if (elapsedSecs >= model.session.timeLimitSeconds) {
                stopMusic();
                model.endSession();
                return;
            }
        }

        //Increases gate speed based on the player's horizontal position
        double speedMultiplier = 2.0 + (model.player.visualX / 300.0);
        model.gateX -= model.gateSpeed * speedMultiplier;

        if (model.gateX <= model.player.visualX + 256 && model.gateX + 120 >= model.player.visualX) {
            model.evaluatePassage();
            if (model.state != GameState.PLAYING) {
                stopMusic();
                return;
            }
        }
        
        if (model.gateX < -150) {
            model.prepareNextQuestion();
        }
    }
}

// ==========================================
// VIEW
// ==========================================
class GameView extends JPanel {
    private GameModel model;
    private Image bgImage;
    private Image[][] planeAvatars = new Image[10][2];
    private Image[][] planeUpAvatars = new Image[10][2];
    private Image[][] planeDownAvatars = new Image[10][2];

    public GameView(GameModel model, GameController controller) {
        this.model = model;
        setPreferredSize(new Dimension(800, 550));
        setBackground(new Color(245, 245, 245));
        setFocusable(true);
        addKeyListener(controller);
        
        loadAssets();
    }
    
    private void loadAssets() {
        System.out.println("Working directory: " + System.getProperty("user.dir"));
        bgImage = new ImageIcon("sprites/background.png").getImage();

        for (int i = 1; i <= 10; i++) {
            for (int frame = 1; frame <= 2; frame++) {
                planeAvatars[i - 1][frame - 1] = new ImageIcon("sprites/Plane" + i + "Idle" + frame + ".png").getImage();
                planeUpAvatars[i - 1][frame - 1] = new ImageIcon("sprites/Plane" + i + "Up" + frame + ".png").getImage();
                planeDownAvatars[i - 1][frame - 1] = new ImageIcon("sprites/Plane" + i + "Down" + frame + ".png").getImage();
            }
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2d = (Graphics2D) g;
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        if (bgImage != null && model.state == GameState.PLAYING) {
            g2d.drawImage(bgImage, 0, 100, 800, 450, this);
        }

        if (model.state == GameState.START_MENU) drawMainMenu(g2d);
        else if (model.state == GameState.SETTINGS) drawSettings(g2d);
        else if (model.state == GameState.PLAYING) drawGame(g2d);
        else if (model.state == GameState.EXIT_CONFIRM) {
            drawGame(g2d); 
            drawExitPrompt(g2d);
        }
    }

    private void drawMainMenu(Graphics2D g2d) {
        g2d.setFont(new Font("Arial", Font.BOLD, 60));
        g2d.setColor(Color.BLACK);
        g2d.drawString("MATH COACH", 180, 150);
        
        g2d.setFont(new Font("Arial", Font.PLAIN, 18));
        g2d.drawString("High Score: " + model.repo.getInt("HighScore", 0), 340, 200);

        String[] opts = {"Start Game Session", "Settings / Configuration", "Exit Game"};
        g2d.setFont(new Font("Arial", Font.BOLD, 30));
        for (int i = 0; i < opts.length; i++) {
            if (model.menuSelection == i) g2d.setColor(new Color(40, 120, 255));
            else g2d.setColor(Color.DARK_GRAY);
            g2d.drawString((model.menuSelection == i ? "> " : "") + opts[i], 220, 320 + (i * 70));
        }
    }

    private void drawSettings(Graphics2D g2d) {
        g2d.setColor(Color.BLACK);
        g2d.setFont(new Font("Arial", Font.BOLD, 36));
        g2d.drawString("Game Configuration", 220, 80);
        
        g2d.drawLine(100, 100, 700, 100);

        g2d.setFont(new Font("Arial", Font.BOLD, 22));
        String[] labels = {"Difficulty (Op/Grade):", "Gate Speed:", "Player Avatar:", "Question Limit:", "Time Limit (Sec):", "Gate Count:", "Music Track:", "Music Volume:", "Save & Return"};
        
        String difficultyName = "Level " + model.difficulty;
        switch(model.difficulty) {
            case 1: difficultyName = "Level 1 (+ / -)"; break;
            case 2: difficultyName = "Level 2 (x / ÷)"; break;
            case 3: difficultyName = "Level 3 (Modulo)"; break;
            case 4: difficultyName = "Level 4 (Exponents)"; break;
            case 5: difficultyName = "Level 5 (Logarithms)"; break;
        }
        
        String[] values = {
            "<  " + difficultyName + "  >",
            "<  " + String.format("%.1f", model.gateSpeed) + "  >",
            "<  Plane " + model.avatarId + "  >",
            "<  " + (model.qLimit == 0 ? "Infinite" : model.qLimit) + "  >",
            "<  " + (model.tLimit == 0 ? "Infinite" : model.tLimit) + "  >",
            "<  " + model.answerCount + "  >",
            "<  Learning Song " + model.musicTrack + "  >",
            "<  " + model.musicVolume + "%  >",
            ""
        };

        for (int i = 0; i < labels.length; i++) {
            g2d.setColor(model.menuSelection == i ? new Color(40, 120, 255) : Color.DARK_GRAY);
            g2d.drawString(labels[i], 100, 140 + (i * 42));
            g2d.drawString(values[i], 390, 140 + (i * 42));
        }
        
        Image sprite = planeAvatars[model.avatarId - 1][0];

        if (sprite != null && sprite.getWidth(this) > 0 && sprite.getHeight(this) > 0) {
            int width = sprite.getWidth(this);
            int height = sprite.getHeight(this);

            double scale = Math.min(100.0 / width, 100.0 / height);

            int drawWidth = (int)(width * scale);
            int drawHeight = (int)(height * scale);

            g2d.drawImage(sprite, 670, 195, drawWidth, drawHeight, this);
        }
        
        g2d.setColor(Color.GRAY);
        g2d.setFont(new Font("Arial", Font.ITALIC, 16));
        g2d.drawString("Use Left/Right arrows to adjust, Enter to save.", 220, 520);
    }

    private void drawGame(Graphics2D g2d) {
        g2d.setColor(Color.BLACK);
        
        g2d.setFont(new Font("Arial", Font.PLAIN, 18));
        g2d.drawString("Score: " + model.session.score, 20, 30);
        g2d.drawString("Streak: " + model.session.streak, 20, 60);
        g2d.drawString("Correct: " + model.session.correctCount, 650, 30);
        g2d.drawString("Incorrect: " + model.session.incorrectCount, 650, 60);

        g2d.setFont(new Font("Arial", Font.BOLD, 48));
        String eq = model.currentQuestion.equation + " = ?";
        g2d.drawString(eq, 400 - (g2d.getFontMetrics().stringWidth(eq) / 2), 65);

        g2d.setStroke(new BasicStroke(2));
        g2d.drawLine(0, 100, 800, 100); 

        int px = (int)model.player.visualX;
        int py = (int) model.player.visualY;

        if (model.player.animationDirection == 0) {
            py += (int)(Math.sin(System.currentTimeMillis() * 0.003) * 4);
        }
        
        int avatarIndex = model.player.avatarId - 1;
        int frame = model.player.animationFrame;

        Image sprite = planeAvatars[avatarIndex][frame];

        if (model.player.animationDirection == -1) {
            sprite = planeUpAvatars[avatarIndex][frame];
        } else if (model.player.animationDirection == 1) {
            sprite = planeDownAvatars[avatarIndex][frame];
        }

        if (sprite != null && sprite.getWidth(this) > 0 && sprite.getHeight(this) > 0) {
            int width = sprite.getWidth(this);
            int height = sprite.getHeight(this);
            double scale = Math.min(256.0 / width, 144.0 / height);
            int drawWidth = (int)(width * scale);
            int drawHeight = (int)(height * scale);

            double t = model.player.transitionProgress;
            double tilt = Math.sin(t * Math.PI) * 0.14;

            if (model.player.animationDirection == 1) {
                tilt = -tilt;
            }

            Graphics2D planeGraphics = (Graphics2D) g2d.create();

            planeGraphics.rotate(tilt + model.player.horizontalTilt, px + drawWidth / 2.0, py);

            planeGraphics.drawImage(sprite, px, py - drawHeight / 2, drawWidth, drawHeight, this);

            planeGraphics.dispose();
        } else {
            g2d.setColor(Color.BLUE);
            g2d.fillRect(px, py - 20, 40, 40);
        }

        
        int gateWidth = 120;
        int barrierHeight = 10;
        int gateX = (int)model.gateX;

        //Draws the barriers separating the answer passages
        for (int i = 0; i <= model.currentGates.length; i++) {
            int barrierY = model.getBarrierY(i);

            g2d.setColor(Color.DARK_GRAY);
            g2d.fillRect(gateX, barrierY - barrierHeight / 2, gateWidth, barrierHeight);

            g2d.setColor(Color.LIGHT_GRAY);
            g2d.drawRect(gateX, barrierY - barrierHeight / 2, gateWidth, barrierHeight);
        }

        //Draws the answers between the barriers
        g2d.setFont(new Font("Arial", Font.BOLD, 26));
        FontMetrics metrics = g2d.getFontMetrics();

        for (AnswerGate gate : model.currentGates) {
            int gy = model.getLaneY(gate.lane);
            String answer = String.valueOf(gate.answer);

            int textX = gateX + (gateWidth - metrics.stringWidth(answer)) / 2;
            int textY = gy + (metrics.getAscent() - metrics.getDescent()) / 2;

            g2d.setColor(Color.BLACK);
            g2d.drawString(answer, textX, textY);
        }

    }

    private void drawExitPrompt(Graphics2D g2d) {
        g2d.setColor(new Color(0, 0, 0, 200));
        g2d.fillRect(0, 0, 800, 550);
        
        g2d.setColor(Color.WHITE);
        g2d.fillRoundRect(200, 150, 400, 200, 20, 20);
        
        g2d.setColor(Color.BLACK);
        g2d.setFont(new Font("Arial", Font.BOLD, 24));
        g2d.drawString("Exit Session?", 320, 200);
        g2d.setFont(new Font("Arial", Font.PLAIN, 16));
        g2d.drawString("Your score will be saved to your progress log.", 240, 230);
        
        g2d.setFont(new Font("Arial", Font.BOLD, 24));
        g2d.setColor(model.menuSelection == 0 ? new Color(40, 120, 255) : Color.BLACK);
        g2d.drawString(model.menuSelection == 0 ? "> YES <" : "YES", 280, 300);
        
        g2d.setColor(model.menuSelection == 1 ? new Color(40, 120, 255) : Color.BLACK);
        g2d.drawString(model.menuSelection == 1 ? "> NO <" : "NO", 450, 300);
    }
}
