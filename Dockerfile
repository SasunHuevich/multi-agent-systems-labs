FROM amazoncorretto:17

ENV DISPLAY=:0

WORKDIR /MAS

ARG TASK
COPY lib/jade.jar .
COPY task_${TASK}/src/*.java .

RUN javac -cp jade.jar *.java

CMD ["java", "-cp", ".:jade.jar", "Main"]