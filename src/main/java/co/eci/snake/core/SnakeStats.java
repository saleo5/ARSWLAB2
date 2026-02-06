package co.eci.snake.core;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

public final class SnakeStats {
  private final List<Snake> snakes;
  private final List<Snake> deadSnakes = new CopyOnWriteArrayList<>();

  public SnakeStats(List<Snake> snakes) {
    this.snakes = Objects.requireNonNull(snakes);
  }

  public synchronized int getLongestSnakeId() {
    int maxLen = -1;
    int id = -1;
    for (int i = 0; i < snakes.size(); i++) {
      int len = snakes.get(i).length();
      if (len > maxLen) {
        maxLen = len;
        id = i;
      }
    }
    return id;
  }

  public synchronized int getLongestSnakeLength() {
    int maxLen = 0;
    for (Snake s : snakes) {
      int len = s.length();
      if (len > maxLen) {
        maxLen = len;
      }
    }
    return maxLen;
  }
  
  public void recordDeath(Snake snake) {
    if (!deadSnakes.contains(snake)) {
      deadSnakes.add(snake);
    }
  }
  
 
  public synchronized int getFirstDeadSnakeId() {
    if (deadSnakes.isEmpty()) {
      return -1;
    }
    Snake firstDead = deadSnakes.get(0);
    return snakes.indexOf(firstDead);
  }
  
  public synchronized boolean hasDeadSnakes() {
    return !deadSnakes.isEmpty();
  }
}