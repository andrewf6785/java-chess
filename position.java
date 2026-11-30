public class position {
    int y;
    int x;

    position(){};

    position(int yPosition, int xPosition){
        y=yPosition;
        x=xPosition;
    }

    position(position newPosition){
        y = newPosition.y;
        x = newPosition.x;
    }

    public void setPosition(int yPosition, int xPosition){
        y=yPosition;
        x=xPosition;
    }


    // i stole this override from google
    @Override 
    public boolean equals(Object obj){
        if (this == obj) {
            return true;
        }
        // 2. Check for null and verify exact class match
        if (obj == null || getClass() != obj.getClass()) {
            return false;
        }
        // 3. Cast the Object to your specific class
        position other = (position) obj;
        // 4. Compare significant fields (use == for primitives, Objects.equals for objects)
        return x == other.x && y==other.y;
    }
    }

