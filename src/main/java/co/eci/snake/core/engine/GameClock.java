package co.eci.snake.core.engine;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import co.eci.snake.core.GameState;

public final class GameClock implements AutoCloseable {
  private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
  private final long periodMillis;
  private final Runnable tick;
  private final AtomicReference<GameState> state = new AtomicReference<>(GameState.STOPPED);
  
  private final Object pauseLock = new Object();

  public GameClock(long periodMillis, Runnable tick) {
    if (periodMillis <= 0) throw new IllegalArgumentException("periodMillis must be > 0");
    this.periodMillis = periodMillis;
    this.tick = java.util.Objects.requireNonNull(tick, "tick");
  }

  public void start() {
    if (state.compareAndSet(GameState.STOPPED, GameState.RUNNING)) {
      scheduler.scheduleAtFixedRate(() -> {
        if (state.get() == GameState.RUNNING) tick.run();
      }, 0, periodMillis, TimeUnit.MILLISECONDS);
    }
  }

  public void pause() {
    synchronized (pauseLock) {
      state.set(GameState.PAUSED);
    }
  }
  
  public void resume() {
    synchronized (pauseLock) {
      state.set(GameState.RUNNING);
      pauseLock.notifyAll(); 
    }
  }
  
  public void stop() { 
    state.set(GameState.STOPPED); 
  }
  
  public boolean isPaused() { 
    return state.get() == GameState.PAUSED; 
  }
  
  public void waitIfPaused() throws InterruptedException {
    synchronized (pauseLock) {
      while (state.get() == GameState.PAUSED) {
        pauseLock.wait(); 
      }
    }
  }
  
  @Override 
  public void close() { 
    scheduler.shutdownNow(); 
  }
}