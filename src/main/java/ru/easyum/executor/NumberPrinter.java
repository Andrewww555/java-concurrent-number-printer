package ru.easyum.executor;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Реализация с Atomic переменными
 * Красивое логирование и правильное чередование потоков
 */
public class NumberPrinter {

    private static final DateTimeFormatter timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss");

    // Atomic переменные для безопасного доступа из разных потоков
    private final AtomicInteger counter = new AtomicInteger(1);
    private final AtomicBoolean isReverse = new AtomicBoolean(false);
    private final AtomicBoolean reachedOneInReverse = new AtomicBoolean(false);

    private final ReentrantLock lock = new ReentrantLock();
    private final Condition condition = lock.newCondition();
    private volatile String lastMessage = "Поток-2"; // Поток 2 начинает ждать
    private volatile boolean shouldContinue = true;
    private volatile int printedCount = 0; // Счетчик напечатавших потоков

    /**
     * Синхронизированный метод печати
     * Каждый поток печатает то же самое число по очереди
     */
    private synchronized void printNumber(String message) {
        try {
            String timestamp = LocalTime.now().format(timeFormatter);

            // Логика определения числа для печати (как у преподавателя)
            int value = counter.get();

            // Проверяем условие завершения перед печатью
            if (isReverse.get() && message.equals("Поток-2") && value == 1) {
                shouldContinue = false;
                Thread.currentThread().interrupt();
            }

            // Красивое форматирование вывода
            String valueInString = String.format("%2d", (value == 0) ? 1 : value);
            System.out.printf("[%s] %-8s: %s%n", timestamp, message, valueInString);

            // Небольшая пауза для читаемости
            Thread.sleep(1000);

            // Увеличиваем счетчик напечатавших потоков
            printedCount++;

            // Если оба потока напечатали текущее число, меняем counter для следующего числа
            if (printedCount >= 2) {
                if (!isReverse.get() && counter.get() >= 10) {
                    // Достигли 10, начинаем обратный отсчет
                    isReverse.set(true);
                    counter.set(9); // Устанавливаем 9 для обратного отсчета
                } else if (isReverse.get() && counter.get() <= 0) {
                    // Достигли 0 после печати 1, завершаем
                    shouldContinue = false;
                    return;
                } else if (isReverse.get()) {
                    // Обратный отсчет (уменьшаем до 1 включительно)
                    if (counter.get() >= 1) {
                        counter.decrementAndGet();
                    }
                } else {
                    // Прямой отсчет (увеличиваем до 10)
                    if (counter.get() < 10) {
                        counter.incrementAndGet();
                    }
                }
                printedCount = 0; // Сбрасываем счетчик
            }

            // Прерываем если достигли границы
            if (counter.get() < 0 || counter.get() > 10) {
                shouldContinue = false;
                Thread.currentThread().interrupt();
            }

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Задача для потока
     */
    class NumberTask implements Runnable {
        private final String message;

        public NumberTask(String message) {
            this.message = message;
        }

        @Override
        public void run() {
            while (!Thread.currentThread().isInterrupted() && shouldContinue) {
                lock.lock();
                try {
                    // Ждем своей очереди (вдохновлено преподавателем)
                    while (lastMessage.equals(message) && shouldContinue) {
                        if (!shouldContinue) break;
                        condition.await();
                    }

                    if (!shouldContinue) break;

                    // Печатаем число
                    printNumber(message);

                    // Обновляем состояние
                    lastMessage = message;
                    condition.signalAll();

                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                } finally {
                    lock.unlock();
                }
            }
        }
    }

    /**
     * Запуск демонстрации
     */
    public void start() {
        System.out.println("╔══════════════════════════════════════╗");
        System.out.println("║      Красивое чередование потоков    ║");
        System.out.println("║                                      ║");
        System.out.println("╚══════════════════════════════════════╝");
        System.out.println();

        ExecutorService executor = Executors.newFixedThreadPool(2);

        // Создаем задачи в стиле преподавателя
        NumberTask firstTask = new NumberTask("Поток-1");
        NumberTask secondTask = new NumberTask("Поток-2");

        // Запускаем потоки одновременно
        executor.execute(() -> {
            Thread.currentThread().setName("Поток-PING");
            firstTask.run();
        });

        executor.execute(() -> {
            Thread.currentThread().setName("Поток-PONG");
            secondTask.run();
        });

        // Даем поработать 60 секунд (максимум для полного цикла)
        try {
            Thread.sleep(60000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        // Останавливаем
        shouldContinue = false;
        executor.shutdown();

        System.out.println();
        System.out.println("╔══════════════════════════════════════╗");
        System.out.println("║         Демонстрация завершена       ║");
        System.out.println("╚══════════════════════════════════════╝");
    }

    public static void main(String[] args) {
        NumberPrinter demo = new NumberPrinter();
        demo.start();
    }
}