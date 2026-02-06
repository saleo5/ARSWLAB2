# Reporte Lab 2: SnakeRace Concurrente
Samuel Leonardo Albarracín Vergara

---

## Parte II — SnakeRace Concurrente

### 1) ¿Cómo funcionan las serpientes?

Cada serpiente corre en su propio hilo. En SnakeApp:

```java
var exec = Executors.newVirtualThreadPerTaskExecutor();
snakes.forEach(s -> exec.submit(new SnakeRunner(s, board, clock, stats)));
```

Eso crea un virtual thread para cada serpiente. El SnakeRunner es básicamente un loop infinito donde la serpiente decide si gira, se mueve, duerme y repite. Como cada una está en su propio hilo, todas avanzan al mismo tiempo sin esperarse.

---

## 2) Problemas que encontré

Lo primero que hice fue ejecutar el código y ver qué pasaba. La verdad es que a veces se caía sin motivo. Después empecé a leer el código y vi varias cosas mal.

#### **Problema 1: El body de Snake no es seguro para múltiples hilos**

SnakeRunner modifica el `body` (que es un ArrayDeque) mientras que la UI lo lee para dibujarlo. Sin sincronización eso causan `ConcurrentModificationException` o la UI muestra una serpiente rota.

#### **Problema 2: HashSet y HashMap en Board**

Board tiene:

```java
private final Set<Position> mice = new HashSet<>();
private final Map<Position, Position> teleports = new HashMap<>();
```

Cuando múltiples serpientes se mueven, todas acceden a estas colecciones sin sincronización. Eso causa crashes o comportamiento raro.

#### **Problema 3: No hay forma de pausar**

El código original no hacía nada cuando alguien presionaba pausa. Los SnakeRunner seguían corriendo aunque la UI dijera "PAUSED". Pensé en hacer polling (verificar cada 50ms si está pausado) pero eso es CPU waste.

#### **Problema 4: El step() estaba muy sincronizado**

Tenía `synchronized` en todo el método step() lo que significa que una serpiente a la vez. Con 20 serpientes eso iba lentísimo.

---

## 3) Cómo lo arreglé

#### **Para el ArrayDeque:**

Sincronicé los métodos que lo tocan en Snake.java:

```java
public synchronized Deque<Position> snapshot() { 
  return new ArrayDeque<>(body); 
}

public synchronized void advance(Position newHead, boolean grow) {
  body.addFirst(newHead);
  if (grow) maxLength++;
  while (body.size() > maxLength) body.removeLast();
}
```

Así un hilo a la vez puede tocar el body. La UI lee con `snapshot()` que devuelve una copia, evita lecturas rotas.

#### **Para HashSet y HashMap:**

Los cambié por colecciones thread-safe:

```java
private final Set<Position> mice = new CopyOnWriteArraySet<>();
private final Map<Position, Position> teleports = new ConcurrentHashMap<>();
```

CopyOnWriteArraySet copia el array en cada escritura, es más lento pero funciona bien con muchas lecturas. ConcurrentHashMap usa buckets con locks, permite múltiples hilos.

#### **Para la pausa:**

Agregué en GameClock:

```java
public void waitIfPaused() throws InterruptedException {
  synchronized (pauseLock) {
    while (state.get() == GameState.PAUSED) {
      pauseLock.wait(); 
    }
  }
}
```

Y en SnakeRunner llamo esto en cada iteración:

```java
while (!Thread.currentThread().isInterrupted() && !snake.isDead()) {
  clock.waitIfPaused();
  
  maybeTurn();
  var res = board.step(snake);
  // ...
}
```

Los hilos duermen de verdad con `wait()` en lugar de desperdiciar CPU checando.

#### **Para el step():**

Como las colecciones ya son thread-safe, quitarle el `synchronized` dejó que múltiples serpientes se movieran al mismo tiempo.

---

## 4) Las estadísticas

Cuando pausas aparece la serpiente más larga en la barra de abajo. En SnakeStats sincronicé los métodos que cuentan el largo para evitar lecturas raras:

```java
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
```

---

## 5) Probando

Probé con 20 serpientes:

```bash
mvn -q -DskipTests exec:java -Dsnakes=20
```

Funcionó. No se cayó, pausar y reanudar anda bien, no hay errores de concurrencia.