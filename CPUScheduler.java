import java.util.Comparator;
import java.util.Scanner;

public class CPUScheduler {

    static class Process {
        final int id, arrival, burst, priority; // lower priority number = more urgent
        int remaining, completion;

        Process(int id, int arrival, int burst, int priority) {
            this.id = id;
            this.arrival = arrival;
            this.burst = burst;
            this.priority = priority;
        }
    }

    // ---------- Linked list with merge sort ----------
    static class Node<T> {
        T data;
        Node<T> next;
        Node(T data) { this.data = data; }
    }

    static class LinkedList<T> {
        Node<T> head, tail;
        int size;

        void add(T item) {
            Node<T> n = new Node<>(item);
            if (head == null) head = tail = n;
            else { tail.next = n; tail = n; }
            size++;
        }

        void sort(Comparator<T> c) {
            head = mergeSort(head, c);
            tail = head;
            while (tail != null && tail.next != null) tail = tail.next;
        }

        private Node<T> mergeSort(Node<T> h, Comparator<T> c) {
            if (h == null || h.next == null) return h;
            Node<T> slow = h, fast = h.next;
            while (fast != null && fast.next != null) {
                slow = slow.next;
                fast = fast.next.next;
            }
            Node<T> second = slow.next;
            slow.next = null;
            return merge(mergeSort(h, c), mergeSort(second, c), c);
        }

        private Node<T> merge(Node<T> a, Node<T> b, Comparator<T> c) {
            Node<T> dummy = new Node<>(null), t = dummy;
            while (a != null && b != null) {
                if (c.compare(a.data, b.data) <= 0) { t.next = a; a = a.next; }
                else { t.next = b; b = b.next; }
                t = t.next;
            }
            t.next = (a != null) ? a : b;
            return dummy.next;
        }
    }

    // ---------- Circular queue (array) ----------
    static class CircularQueue {
        private final Process[] items;
        private int front, count;

        CircularQueue(int capacity) { items = new Process[capacity]; }

        boolean isEmpty() { return count == 0; }

        void enqueue(Process p) {
            if (count == items.length) throw new IllegalStateException("Queue full");
            items[(front + count)%items.length] = p;
            count++;
        }

        Process dequeue() {
            Process p = items[front];
            front = (front + 1) % items.length;
            count--;
            return p;
        }
    }

    // ---------- Priority queue (binary min-heap) ----------
    static class MinHeap {
        private final Process[] heap;
        private final Comparator<Process> cmp;
        private int size;

        MinHeap(int capacity, Comparator<Process> cmp) {
            heap = new Process[capacity];
            this.cmp = cmp;
        }

        boolean isEmpty() { return size == 0; }

        void insert(Process p) {
            int i = size++;
            while (i > 0 && cmp.compare(p, heap[(i - 1) / 2]) < 0) {
                heap[i] = heap[(i - 1) / 2];
                i = (i - 1) / 2;
            }
            heap[i] = p;
        }

        Process remove() {
            Process top = heap[0];
            Process last = heap[--size];
            int i = 0;
            while (2 * i + 1 < size) {
                int child = 2 * i + 1;
                if (child + 1 < size && cmp.compare(heap[child + 1], heap[child]) < 0) child++;
                if (cmp.compare(last, heap[child]) <= 0) break;
                heap[i] = heap[child];
                i = child;
            }
            heap[i] = last;
            return top;
        }
    }

    // ---------- Scheduling algorithms ----------
    static class Slice {
        final String label;
        final int start, end;
        Slice(String label, int start, int end) {
            this.label = label;
            this.start = start;
            this.end = end;
        }
    }

    static LinkedList<Slice> fcfs(LinkedList<Process> list) {
        LinkedList<Slice> gantt = new LinkedList<>();
        int time = 0;
        for (Node<Process> n = list.head; n != null; n = n.next) {
            Process p = n.data;
            if (time < p.arrival) {
                gantt.add(new Slice("idle", time, p.arrival));
                time = p.arrival;
            }
            gantt.add(new Slice("P" + p.id, time, time + p.burst));
            time += p.burst;
            p.completion = time;
        }
        return gantt;
    }

    // Non-preemptive; used for both SJF and Priority
    static LinkedList<Slice> byHeap(LinkedList<Process> list, Comparator<Process> cmp) {
        LinkedList<Slice> gantt = new LinkedList<>();
        MinHeap ready = new MinHeap(list.size, cmp);
        Node<Process> next = list.head;
        int time = 0;
        while (next != null || !ready.isEmpty()) {
            if (ready.isEmpty() && time < next.data.arrival) {
                gantt.add(new Slice("idle", time, next.data.arrival));
                time = next.data.arrival;
            }
            while (next != null && next.data.arrival <= time) {
                ready.insert(next.data);
                next = next.next;
            }
            Process p = ready.remove();
            gantt.add(new Slice("P" + p.id, time, time + p.burst));
            time += p.burst;
            p.completion = time;
        }
        return gantt;
    }

    static LinkedList<Slice> roundRobin(LinkedList<Process> list, int quantum) {
        LinkedList<Slice> gantt = new LinkedList<>();
        CircularQueue ready = new CircularQueue(list.size);
        for (Node<Process> n = list.head; n != null; n = n.next) n.data.remaining = n.data.burst;
        Node<Process> next = list.head;
        int time = 0;
        while (next != null || !ready.isEmpty()) {
            if (ready.isEmpty() && time < next.data.arrival) {
                gantt.add(new Slice("idle", time, next.data.arrival));
                time = next.data.arrival;
            }
            while (next != null && next.data.arrival <= time) {
                ready.enqueue(next.data);
                next = next.next;
            }
            Process p = ready.dequeue();
            int run = Math.min(quantum, p.remaining);
            gantt.add(new Slice("P" + p.id, time, time + run));
            time += run;
            p.remaining -= run;
            // New arrivals join before the interrupted process
            while (next != null && next.data.arrival <= time) {
                ready.enqueue(next.data);
                next = next.next;
            }
            if (p.remaining > 0) ready.enqueue(p);
            else p.completion = time;
        }
        return gantt;
    }

    // ---------- Output ----------
    static double report(String name, LinkedList<Process> list, LinkedList<Slice> gantt) {
        System.out.println("\n===== " + name + " =====");
        System.out.print("Gantt chart: ");
        for (Node<Slice> n = gantt.head; n != null; n = n.next)
            System.out.printf("[%d %s %d] ", n.data.start, n.data.label, n.data.end);
        System.out.println("\n\nPID  Arrival  Burst  Priority  Completion  Turnaround  Waiting");
        double totalTat = 0, totalWait = 0;
        for (Node<Process> n = list.head; n != null; n = n.next) {
            Process p = n.data;
            int tat = p.completion - p.arrival, wait = tat - p.burst;
            totalTat += tat;
            totalWait += wait;
            System.out.printf("P%-4d%-9d%-7d%-10d%-12d%-12d%d%n",
                    p.id, p.arrival, p.burst, p.priority, p.completion, tat, wait);
        }
        System.out.printf("Average turnaround: %.2f%nAverage waiting: %.2f%n",
                totalTat / list.size, totalWait / list.size);
        return totalWait / list.size;
    }

    static int readInt(Scanner sc, String prompt, int min) {
        while (true) {
            System.out.print(prompt);
            if (!sc.hasNext()) System.exit(0);
            String s = sc.next();
            try {
                int v = Integer.parseInt(s);
                if (v >= min) return v;
            } catch (NumberFormatException ignored) { }
            System.out.println("Enter a whole number, at least " + min + ".");
        }
    }

    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);
        int n = readInt(sc, "Number of processes: ", 1);
        LinkedList<Process> list = new LinkedList<>();
        for (int i = 1; i <= n; i++) {
            System.out.println("Process P" + i);
            int arrival = readInt(sc, "  Arrival time: ", 0);
            int burst = readInt(sc, "  Burst time: ", 1);
            int priority = readInt(sc, "  Priority (1 = highest): ", 1);
            list.add(new Process(i, arrival, burst, priority));
        }
        list.sort(Comparator.<Process>comparingInt(p -> p.arrival));

        Comparator<Process> sjf = Comparator.<Process>comparingInt(p -> p.burst)
                .thenComparingInt(p -> p.arrival).thenComparingInt(p -> p.id);
        Comparator<Process> pri = Comparator.<Process>comparingInt(p -> p.priority)
                .thenComparingInt(p -> p.arrival).thenComparingInt(p -> p.id);

        while (true) {
            System.out.println("\n1.FCFS  2.SJF  3.Priority  4.Round Robin  5.Compare all  0.Exit");
            int choice = readInt(sc, "Choice: ", 0);
            if (choice == 0) break;
            if (choice == 1) report("FCFS", list, fcfs(list));
            else if (choice == 2) report("SJF", list, byHeap(list, sjf));
            else if (choice == 3) report("Priority", list, byHeap(list, pri));
            else if (choice == 4) report("Round Robin", list, roundRobin(list, readInt(sc, "Time quantum: ", 1)));
            else if (choice == 5) {
                int q = readInt(sc, "Time quantum: ", 1);
                String[] names = {"FCFS", "SJF", "Priority", "Round Robin"};
                double[] avg = new double[4];
                avg[0] = report(names[0], list, fcfs(list));
                avg[1] = report(names[1], list, byHeap(list, sjf));
                avg[2] = report(names[2], list, byHeap(list, pri));
                avg[3] = report(names[3], list, roundRobin(list, q));
                int best = 0;
                for (int i = 1; i < 4; i++) if (avg[i] < avg[best]) best = i;
                System.out.printf("%nLowest average waiting time: %s (%.2f)%n", names[best], avg[best]);
            } else System.out.println("Invalid choice.");
        }
    }
}
