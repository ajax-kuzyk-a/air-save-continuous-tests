FROM mcr.microsoft.com/playwright/java:v1.47.0-jammy

COPY build/libs/air-save-continuous-tests.jar /app/app.jar

EXPOSE 8000

COPY start-with-xvfb.sh /usr/local/bin/start-with-xvfb.sh
RUN chmod +x /usr/local/bin/start-with-xvfb.sh
CMD ["/usr/local/bin/start-with-xvfb.sh"]
