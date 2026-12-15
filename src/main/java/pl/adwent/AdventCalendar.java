package pl.adwent;

import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;

import java.util.*;

/** Dane jednego postawionego kalendarza + referencje do encji (runtime). */
public final class AdventCalendar {
    public enum UnlockMode {
        DATE("Wg daty (grudzień)"), FREE("Dowolnie (zawsze otwarte)");
        public final String display;
        UnlockMode(String d) { display = d; }
        public UnlockMode next() { return this == DATE ? FREE : DATE; }
    }

    public final String id;
    public CalendarType type;
    public String world = "world";
    public double x, y, z;
    public float yaw;
    public double scale = 1.0;
    public UnlockMode mode = UnlockMode.DATE;
    public int simulatedDay = 0;
    public long seed;
    public boolean shuffle = true;
    public String label;
    public final Map<UUID, Set<Integer>> opened = new HashMap<>();

    // runtime
    public ItemDisplay house;
    public final Map<Integer, ItemDisplay> closed = new HashMap<>();
    public final Map<Integer, ItemDisplay> open = new HashMap<>();
    public final List<Entity> entities = new ArrayList<>();
    public final List<int[]> tickets = new ArrayList<>();

    public AdventCalendar(String id, CalendarType type) {
        this.id = id;
        this.type = type;
    }

    public boolean spawned() {
        return house != null && house.isValid();
    }

    public String title() {
        return (label != null && !label.isBlank()) ? label : type.display;
    }

    public int openedCount() {
        int n = 0;
        for (Set<Integer> s : opened.values()) n += s.size();
        return n;
    }
}
