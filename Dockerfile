FROM amazoncorretto:17

ENV DISPLAY=:0

WORKDIR /MAS

COPY lib/jade.jar .
COPY src/Main.java .

RUN javac -cp jade.jar Main.java

CMD ["java", "-cp", ".:jade.jar", "Main"]