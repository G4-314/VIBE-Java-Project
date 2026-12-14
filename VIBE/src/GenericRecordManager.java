import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

public class GenericRecordManager<T> {

    private final List<T> records = new ArrayList<>();

    public void addRecord(T record) {
        records.add(record);
    }

    public T getRecord(int index) {
        return records.get(index);
    }

    public T removeRecord(int index) {
        return records.remove(index);
    }

    public int countRecords() {
        return records.size();
    }

    public void displayRecords(Consumer<? super T> displayAction) {
        displayRecords(records, displayAction);
    }

    public <R> List<R> mapRecords(Function<? super T, ? extends R> mapper) {
        List<R> mappedRecords = new ArrayList<>(records.size());
        for (T record : records) {
            mappedRecords.add(mapper.apply(record));
        }
        return mappedRecords;
    }

    public static <E> void displayRecords(
            Iterable<? extends E> records, Consumer<? super E> displayAction) {
        for (E record : records) {
            displayAction.accept(record);
        }
    }
}
