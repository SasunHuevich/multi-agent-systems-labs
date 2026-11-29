import jade.core.Profile;
import jade.core.ProfileImpl;
import jade.core.Runtime;
import jade.wrapper.AgentContainer;

public class Main {
    public static void main(String[] args) {
        // Получаем экземпляр Runtime JADE
        Runtime rt = Runtime.instance();

        // Создаем профиль по умолчанию
        Profile p = new ProfileImpl();

        // Устанавливаем параметр, который активирует GUI (RMA)
        p.setParameter(Profile.GUI, "true");

        // Создаем и запускаем главный контейнер
        AgentContainer mainContainer = rt.createMainContainer(p);

        System.out.println("Главный контейнер JADE запущен. GUI должен открыться.");
    }
}