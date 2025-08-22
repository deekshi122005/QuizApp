package com.quiz;

import javax.swing.*;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;
import java.util.List;


public class ProQuizApp extends JFrame {

    private static final long serialVersionUID = 1L;

    // === Question class ===
    static class Question {
        String text;
        String[] opts;
        char answer; // A,B,C,D
        Question(String t, String[] o, char a) { text=t; opts=o; answer=a; }
    }

    // === UI & State ===
    private CardLayout cl = new CardLayout();
    private JPanel cards = new JPanel(cl);
    private JTextField nameField;
    private JTextArea questionArea;
    private JRadioButton[] opts = new JRadioButton[4];
    private ButtonGroup bg = new ButtonGroup();
    private JLabel timerLabel, progressLabel;
    private JProgressBar progress;
    private Timer timer;
    private int timeLeft;
    private JButton nextBtn, skipBtn, pauseBtn;

    private List<Question> quizSet;
    private int qIndex = 0;
    private double score = 0;
    private List<String[]> review = new ArrayList<>();
    private String user;
    private Map<Character, Character> order = new HashMap<>();

    public ProQuizApp() {
        super("ProQuizApp");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(700,550);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        add(header(), BorderLayout.NORTH);
        add(cards, BorderLayout.CENTER);

        cards.add(start(), "start");
        cards.add(quiz(), "quiz");
        cards.add(result(), "result");

        setIconImage(new BufferedImage(16,16,BufferedImage.TYPE_INT_ARGB));
        cl.show(cards, "start");
    }

    // === Header ===
    private JComponent header() {
        return new JComponent() {
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g;
                g2.setPaint(new GradientPaint(0,0,new Color(30,60,114), getWidth(),getHeight(),new Color(42,82,152)));
                g2.fillRect(0,0,getWidth(),getHeight());
                g2.setColor(Color.WHITE);
                g2.setFont(getFont().deriveFont(Font.BOLD, 20f));
                g2.drawString("ProQuizApp",15,30);
            }
        };
    }

    // === Start Panel ===
    private JPanel start() {
        JPanel p = new JPanel(new GridBagLayout());
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(8,8,8,8);

        JLabel l = new JLabel("Enter Name:");
        gc.gridx=0; gc.gridy=0; p.add(l,gc);

        nameField = new JTextField(15);
        gc.gridx=1; gc.gridy=0; p.add(nameField,gc);

        JButton start = new JButton("Start");
        gc.gridx=0; gc.gridy=1; gc.gridwidth=2; p.add(start,gc);

        start.addActionListener(e -> {
            user = nameField.getText().trim();
            if(user.isEmpty()){ JOptionPane.showMessageDialog(this,"Enter your name!"); return; }
            quizSet = loadQuestions(); Collections.shuffle(quizSet);
            qIndex=0; score=0; review.clear();
            loadQ(); cl.show(cards,"quiz");
        });
        return p;
    }

    // === Quiz Panel ===
    private JPanel quiz() {
        JPanel p = new JPanel(new BorderLayout(10,10));
        p.setBorder(new EmptyBorder(10,10,10,10));

        questionArea = new JTextArea(4,50);
        questionArea.setLineWrap(true); questionArea.setWrapStyleWord(true);
        questionArea.setEditable(false);
        p.add(new JScrollPane(questionArea), BorderLayout.NORTH);

        JPanel center = new JPanel(new GridLayout(4,1,5,5));
        for(int i=0;i<4;i++){ opts[i]=new JRadioButton(); bg.add(opts[i]); center.add(opts[i]); }

        nextBtn=new JButton("Next"); skipBtn=new JButton("Skip"); pauseBtn=new JButton("Pause");
        timerLabel=new JLabel("Time:30"); progressLabel=new JLabel("Progress");
        progress=new JProgressBar(0,100);

        JPanel bottom = new JPanel();
        bottom.add(nextBtn); bottom.add(skipBtn); bottom.add(pauseBtn);
        bottom.add(timerLabel); bottom.add(progressLabel); bottom.add(progress);

        p.add(center, BorderLayout.CENTER);
        p.add(bottom, BorderLayout.SOUTH);

        nextBtn.addActionListener(e -> {
            char chosen=' '; for(int i=0;i<4;i++) if(opts[i].isSelected()) chosen=(char)('A'+i);
            if(chosen==' '){ JOptionPane.showMessageDialog(this,"Choose an option or Skip"); return; }
            submit(chosen);
        });

        skipBtn.addActionListener(e -> submit(' '));
        pauseBtn.addActionListener(e -> { 
            if(timer!=null){ 
                if(timer.isRunning()){ timer.stop(); pauseBtn.setText("Resume"); }
                else { timer.start(); pauseBtn.setText("Pause"); } 
            } 
        });

        return p;
    }

    // === Load question ===
    private void loadQ() {
        if(qIndex>=quizSet.size()){ finish(); return; }
        bg.clearSelection();
        Question q = quizSet.get(qIndex);

        List<Character> orderList = Arrays.asList('A','B','C','D'); Collections.shuffle(orderList); order.clear();
        for(int i=0;i<4;i++){ char disp=(char)('A'+i); char orig=orderList.get(i); opts[i].setText(disp+") "+q.opts[orig-'A']); order.put(disp,orig); }

        questionArea.setText((qIndex+1)+". "+q.text);

        timeLeft=30; timerLabel.setText("Time:"+timeLeft);
        if(timer!=null) timer.stop();
        timer = new Timer(1000, e->{ timeLeft--; timerLabel.setText("Time:"+timeLeft); if(timeLeft<=0) submit(' '); });
        timer.start();

        progress.setValue((int)(100.0*qIndex/quizSet.size())); progressLabel.setText("Q "+(qIndex+1)+"/"+quizSet.size());
    }

    private void submit(char disp) {
        if (timer != null) timer.stop(); // stop timer

        Question q = quizSet.get(qIndex); 
        char mapped = ' '; 
        if (disp != ' ' && order.containsKey(disp)) mapped = order.get(disp);

        boolean correct = (mapped == q.answer);

        if (mapped == ' ') {
            review.add(new String[]{q.text, "Skipped", String.valueOf(q.answer), "Skipped"});
        } else if (correct) {
            score += 1;
            review.add(new String[]{q.text, String.valueOf(mapped), String.valueOf(q.answer), "Correct"});
        } else {
            score -= 0.5;
            review.add(new String[]{q.text, String.valueOf(mapped), String.valueOf(q.answer), "Wrong"});
        }

        qIndex++;
        loadQ(); // load next question
    }

    private void finish() {
        double pct = Math.max(0.0,(score/quizSet.size())*100.0);
        saveLeaderboard(user,score,pct);
        showResult(user,score,pct);
        cl.show(cards,"result");
    }

    private void saveLeaderboard(String name,double score,double pct){
        try{
            List<String[]> entries = new ArrayList<>();
            if(Files.exists(Paths.get("leaderboard.csv"))){ for(String ln: Files.readAllLines(Paths.get("leaderboard.csv"))) entries.add(ln.split(",")); }
            entries.add(new String[]{name,String.valueOf(score),String.format("%.2f",pct)});
            entries.sort((a,b)->Double.compare(Double.parseDouble(b[2]),Double.parseDouble(a[2])));
            PrintWriter pw=new PrintWriter(new FileWriter("leaderboard.csv")); for(String[] arr:entries) pw.println(String.join(",",arr)); pw.close();
        }catch(Exception e){ e.printStackTrace(); }
    }

    private JPanel result(){
        JPanel p = new JPanel(new BorderLayout());
        p.add(new JLabel("Results",SwingConstants.CENTER), BorderLayout.NORTH);
        JButton view=new JButton("View Leaderboard"); p.add(view,BorderLayout.SOUTH);
        view.addActionListener(e -> showLeaderboardDialog());
        return p;
    }

    private void showLeaderboardDialog(){
        try{
            if(!Files.exists(Paths.get("leaderboard.csv"))){ JOptionPane.showMessageDialog(this,"No leaderboard yet!"); return; }
            List<String> lines = Files.readAllLines(Paths.get("leaderboard.csv"));
            DefaultTableModel m = new DefaultTableModel(new String[]{"Name","Score","Percent"},0);
            for(String ln:lines) m.addRow(ln.split(","));
            JTable t = new JTable(m);
            JOptionPane.showMessageDialog(this,new JScrollPane(t),"Leaderboard",JOptionPane.INFORMATION_MESSAGE);
        }catch(Exception e){ e.printStackTrace(); }
    }

    private void showResult(String n,double sc,double pct){
        JTextArea area = new JTextArea(); area.setEditable(false);
        area.append("Name: "+n+"\nScore: "+sc+"\nPercent: "+pct+"%\n\nReview:\n");
        for(String[] r:review) area.append(r[0]+" | Your:"+r[1]+" | Correct:"+r[2]+" | "+r[3]+"\n");
        JOptionPane.showMessageDialog(this,new JScrollPane(area),"Detailed Results",JOptionPane.INFORMATION_MESSAGE);
    }

    private List<Question> loadQuestions() {
        List<Question> list = new ArrayList<>();
        String path = "questions.csv"; // Make sure CSV is in project root

        try (BufferedReader br = new BufferedReader(new FileReader(path))) {
            String line;
            br.readLine(); // Skip header
            while ((line = br.readLine()) != null) {
                String[] parts = line.split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)", -1); // Handles commas properly
                if (parts.length < 6) continue; // skip invalid lines
                String qText = parts[0];
                String[] options = Arrays.copyOfRange(parts, 1, 5);
                char ans = parts[5].trim().charAt(0); // A/B/C/D
                list.add(new Question(qText, options, ans));
            }
        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this,"Error loading questions! "+e.getMessage());
        }
        return list;
    }


    public static void main(String[] args){ SwingUtilities.invokeLater(() -> new ProQuizApp().setVisible(true)); }
}
