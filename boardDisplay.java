import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.JLabel;
import javax.swing.JTextField;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import java.awt.BorderLayout;
import java.awt.GridBagLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;

public class boardDisplay extends JPanel {
    static boardDisplay display;
    static JFrame window;
    static BlockingQueue<String> input = new ArrayBlockingQueue<String>(1);
    static volatile String endReason;
    static Runnable resignAction;

    JPanel controls = new JPanel(new GridBagLayout());
    JLabel turn = new JLabel(" ",JLabel.CENTER);
    JLabel prompt = new JLabel(" ",JLabel.CENTER);
    JTextField inputField = new JTextField(14);
    JLabel message = new JLabel(" ",JLabel.CENTER);
    JButton resignButton = new JButton("Resign");

    int[][] identifiers = new int[8][8];
    boolean[][] colors = new boolean[8][8];
    int round;
    Boolean playerColor;
    boolean waiting;

    String[][] drawings = {
        {""},
        new pawnRepresentation().representations.split("\n"),
        new knightRepresentation().representation.split("\n"),
        new bishopRepresentation().representation.split("\n"),
        new rookRepresentation().representation.split("\n"),
        new queenRepresentation().representation.split("\n"),
        new kingRepresentation().representation.split("\n")
    };

    boardDisplay(){
        setBackground(new Color(22,27,32));
        controls.setBackground(getBackground());
        controls.setPreferredSize(new Dimension(300,0));
        JPanel entry = new JPanel();
        entry.setLayout(new BoxLayout(entry,BoxLayout.Y_AXIS));
        entry.setOpaque(false);
        turn.setForeground(new Color(243,238,219));
        turn.setFont(new Font(Font.MONOSPACED,Font.BOLD,16));
        turn.setAlignmentX(0.5f);
        prompt.setForeground(new Color(180,191,198));
        prompt.setAlignmentX(0.5f);
        message.setForeground(new Color(235,172,121));
        message.setAlignmentX(0.5f);
        inputField.setFont(new Font(Font.MONOSPACED,Font.PLAIN,16));
        inputField.setHorizontalAlignment(JTextField.CENTER);
        inputField.setMaximumSize(new Dimension(250,38));
        inputField.setPreferredSize(new Dimension(250,38));
        inputField.setBackground(new Color(38,48,55));
        inputField.setForeground(new Color(243,238,219));
        inputField.setCaretColor(new Color(243,238,219));
        inputField.setBorder(BorderFactory.createLineBorder(new Color(100,120,130)));
        inputField.setEnabled(false);
        inputField.addActionListener(e -> {
            if(endReason!=null || !inputField.isEnabled())return;
            input.offer(inputField.getText().trim());
            inputField.setText("");
            inputField.setEnabled(false);
            message.setText(" ");
        });
        entry.add(turn);
        entry.add(Box.createVerticalStrut(18));
        entry.add(prompt);
        entry.add(Box.createVerticalStrut(10));
        entry.add(inputField);
        entry.add(Box.createVerticalStrut(12));
        entry.add(message);
        controls.add(entry);
        resignButton.setEnabled(false);
        resignButton.addActionListener(e -> {
            resignButton.setEnabled(false);
            resignAction.run();
        });
    }

    public static void showBoard(board b){
        // copy the display data so temporary move checks don't change the picture
        int[][] identifiers = new int[8][8];
        boolean[][] colors = new boolean[8][8];
        for(int row=0; row<8; row++){
            for(int column=0; column<8; column++){
                identifiers[row][column]=b.board[row][column].identifier;
                colors[row][column]=b.board[row][column].getColor();
            }
        }
        int round = b.round;

        SwingUtilities.invokeLater(() -> {
            if(display==null){
                display = new boardDisplay();
                window = new JFrame("Chess - ASCII");
                window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
                JPanel contents = new JPanel(new BorderLayout());
                contents.setBackground(display.getBackground());
                contents.add(display,BorderLayout.CENTER);
                contents.add(display.controls,BorderLayout.EAST);
                JPanel bottom = new JPanel();
                bottom.setBackground(display.getBackground());
                bottom.add(display.resignButton);
                contents.add(bottom,BorderLayout.SOUTH);
                window.setContentPane(contents);
                window.addWindowListener(new WindowAdapter(){
                    public void windowClosing(WindowEvent e){
                        if(resignAction!=null && display.resignButton.isEnabled() && endReason==null)resignAction.run();
                    }
                });
                Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
                display.setPreferredSize(new Dimension(Math.min(1000,screen.width-380),Math.min(1000,screen.height-80)));
                window.pack();
                window.setLocationRelativeTo(null);
                window.setVisible(true);
            }
            display.identifiers=identifiers;
            display.colors=colors;
            display.round=round;
            display.turn.setText((round%2==0 ? "White" : "Black")+" to move");
            if(!display.waiting)window.setTitle("Chess - ASCII | Round "+round);
            display.repaint();
        });
    }

    public static String formatText(String text){
        return "<html><div style='width: 210px; text-align: center;'>"+text.replace("\n","<br>")+"</div></html>";
    }

    public static String readInput(String text) throws InterruptedException {
        if(endReason!=null)return null;
        SwingUtilities.invokeLater(() -> {
            if(endReason!=null)return;
            display.prompt.setText(formatText(text));
            display.inputField.setText("");
            display.inputField.setEnabled(true);
            display.inputField.requestFocusInWindow();
        });
        String value = input.take();
        return endReason==null ? value : null;
    }

    public static void setResignAction(Runnable action){
        SwingUtilities.invokeLater(() -> {
            resignAction=action;
            display.resignButton.setEnabled(true);
        });
    }

    public static void setPlayerView(boolean white){
        SwingUtilities.invokeLater(() -> {
            display.playerColor=white;
            display.repaint();
        });
    }

    public static void showWaiting(boolean waiting){
        SwingUtilities.invokeLater(() -> {
            display.waiting=waiting;
            display.setVisible(!waiting);
            display.controls.setVisible(!waiting);
            display.resignButton.setText(waiting ? "Disconnect" : "Resign");
            window.setTitle(waiting ? "Chess - Waiting for another player" : "Chess - ASCII | Round "+display.round);
            window.getContentPane().revalidate();
            window.getContentPane().repaint();
        });
    }

    public static void reset(){
        endReason=null;
        input.clear();
        SwingUtilities.invokeLater(() -> {
            display.playerColor=null;
            display.inputField.setText("");
            display.inputField.setEnabled(false);
            display.message.setText(" ");
        });
    }

    public static void waitForOpponent(String text){
        SwingUtilities.invokeLater(() -> {
            display.inputField.setEnabled(false);
            display.prompt.setText(formatText(text));
        });
    }

    public static synchronized void endGame(String reason){
        if(endReason!=null)return;
        endReason=reason;
        input.clear();
        input.offer("\0"); // wake the driver if it is waiting for typed input
        SwingUtilities.invokeLater(() -> {
            display.inputField.setEnabled(false);
            display.resignButton.setEnabled(false);
        });
    }

    public static void showMessage(String text){
        SwingUtilities.invokeLater(() -> display.message.setText(formatText(text)));
    }

    public static void finish(String text){
        SwingUtilities.invokeLater(() -> {
            display.turn.setText("GAME OVER");
            display.prompt.setText(" ");
            display.inputField.setEnabled(false);
            display.resignButton.setEnabled(false);
            display.message.setText(formatText(text));
        });
    }

    @Override
    protected void paintComponent(Graphics g){
        super.paintComponent(g);
        Graphics2D drawing = (Graphics2D)g;
        drawing.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int square = Math.max(1,Math.min((getWidth()-80)/8,(getHeight()-110)/8));
        int startX = (getWidth()-square*8)/2;
        int startY = 60;
        boolean whiteView = playerColor==null ? round%2==0 : playerColor;

        g.setFont(new Font(Font.MONOSPACED,Font.BOLD,16));
        g.setColor(new Color(243,238,219));
        g.drawString("ASCII CHESS",startX,27);
        g.setFont(new Font(Font.MONOSPACED,Font.PLAIN,12));
        g.drawString("White",startX,46);
        g.setColor(new Color(235,172,121));
        g.drawString("Black",startX+60,46);
        g.setColor(new Color(180,191,198));
        g.drawString("Round "+round,startX+square*8-85,46);

        for(int row=0; row<8; row++){
            for(int column=0; column<8; column++){
                int x = startX+column*square;
                int y = startY+row*square;
                g.setColor((row+column)%2==0 ? new Color(55,66,73) : new Color(38,48,55));
                g.fillRect(x,y,square,square);
                int boardRow = whiteView ? row : 7-row;
                int boardColumn = whiteView ? column : 7-column;
                if(identifiers[boardRow][boardColumn]>0){
                    drawPiece(g,drawings[identifiers[boardRow][boardColumn]],colors[boardRow][boardColumn],x,y,square);
                }
            }
        }

        g.setFont(new Font(Font.MONOSPACED,Font.BOLD,14));
        g.setColor(new Color(180,191,198));
        for(int i=0; i<8; i++){
            g.drawString(""+(whiteView ? 8-i : i+1),startX-23,startY+i*square+square/2+5);
            g.drawString(""+(char)(whiteView ? 'a'+i : 'h'-i),startX+i*square+square/2-4,startY+square*8+23);
        }
    }

    public void drawPiece(Graphics g, String[] lines, boolean color, int x, int y, int square){
        int fontSize = Math.max(1,square/lines.length);
        FontMetrics metrics;
        int width;
        while(true){
            g.setFont(new Font(Font.MONOSPACED,Font.BOLD,fontSize));
            metrics = g.getFontMetrics();
            width=0;
            for(String line : lines){
                width=Math.max(width,metrics.stringWidth(line));
            }
            if((width<=square-12 && metrics.getHeight()*lines.length<=square-12) || fontSize==1)break;
            fontSize--;
        }

        int textX = x+(square-width)/2;
        int textY = y+(square-metrics.getHeight()*lines.length)/2+metrics.getAscent();
        g.setColor(color ? new Color(243,238,219) : new Color(235,172,121));
        for(String line : lines){
            g.drawString(line,textX,textY);
            textY+=metrics.getHeight();
        }
    }
}
