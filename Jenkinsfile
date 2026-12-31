pipeline {
    agent any

    triggers {
        // Run every five minutes at stable, Jenkins-selected offsets.
        cron('H/5 * * * *')
    }

    options {
        disableConcurrentBuilds()
        buildDiscarder(logRotator(numToKeepStr: '30'))
        timestamps()
    }

    environment {
        PLAYWRIGHT_BROWSER_HEADLESS = 'true'
    }

    stages {
        stage('Verify Java and Maven') {
            steps {
                bat 'java -version & mvn -version'
            }
        }

        stage('Install Chromium') {
            steps {
                bat 'mvn -B exec:java -Dexec.mainClass=com.microsoft.playwright.CLI -Dexec.args="install chromium"'
            }
        }

        stage('Run test suite') {
            steps {
                bat 'mvn -B clean test'
            }
        }
    }

    post {
        always {
            junit testResults: 'target/surefire-reports/*.xml', allowEmptyResults: true
            allure includeProperties: false, results: [[path: 'target/allure-results']]
            archiveArtifacts artifacts: 'target/surefire-reports/**,target/allure-results/**', allowEmptyArchive: true
        }
    }
}
