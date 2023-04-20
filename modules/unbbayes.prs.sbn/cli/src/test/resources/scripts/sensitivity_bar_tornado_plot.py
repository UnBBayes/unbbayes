import plotly.graph_objects as go
import itertools

# data true
labels = ['Performer_Lane_0uwans2','Performer_Lane_0motn16','Service_Collaboration_1iq2twn','ANDPrecedenceTaskList_Gateway_0z9ba90','Task_Activity_1mizk6r','Performer_Participant_0ycvtel','Task_Activity_0ykhmca','ANDPrecedenceTaskList_Gateway_06vfc7x','Task_Activity_0gm9kom','Task_Activity_07y81cl','Performer_Participant_0vsodfj','Task_Activity_15e33ak','Performer_Participant_0uci2xt','Task_Activity_1vu9vvw','Performer_Lane_08mw5lb','Asset_Flow_1chf9o0','Task_Activity_0qctz4b','Task_Activity_08de82z','Task_Activity_14llohk','Task_Activity_0obqpid','Asset_Flow_1wx7ndn']
negativeData=[0.297116995,0.29013285,0.278756797,0.272066146,0.301990926,0.259118021,0.292054951,0.304285526,0.243988842,0.309259892,0.260387838,0.296317726,0.271007061,0.307886243,0.309787244,0.294275999,0.311135411,0.249551475,0.2825616,0.29556483,0.289444268]
positiveData = [0.353054821,0.306905687,0.386531085,0.340071827,0.348077059,0.392901093,0.315924823,0.328430414,0.405052364,0.325004548,0.390213907,0.311474979,0.388290673,0.312783837,0.32118699,0.333072484,0.314735562,0.430640638,0.313978791,0.328323424,0.304950327]

delta = [a-b for a,b in zip(positiveData,negativeData)]

delta, labels, positiveData, negativeData = zip(*sorted(zip(delta, labels, positiveData, negativeData)))

#convert positiveData
def Convert(lst):
    return [ -i for i in lst ]
sr3 = negativeData
#sr3 = Convert(negativeData)
fig = go.Figure()
fig.add_trace(go.Bar(y=labels, x=positiveData,
                base=0,
                marker_color='rgb(158,202,225)',
                name='Max',
                marker_line_color='rgb(8,48,107)',
                orientation='h',
                marker_line_width=1.5,
                opacity= 0.7,
                text = positiveData,
                textposition='auto',
                #texttemplate = "%{x:,s} "
))

fig.add_trace(go.Bar(y=labels, x=negativeData,
                #base=sr3,
                base=0,
                marker_color='crimson',
                name='Min',
                marker_line_color='red',
                orientation='h',
                marker_line_width=1.5,
                opacity= 0.7,
                #text = sr3,
                text = negativeData,
                textposition='auto',
                #texttemplate = "%{x:,s} "
))

fig.update_layout(
    height=500,
     margin=dict(t=50,l=10,b=10,r=10),
title_text="What-if sensitivity analysis (true state)",
 title_font_family="sans-serif",
 title_font_size = 25,
 title_font_color="darkblue",
 title_x=0.5 #to adjust the position along x-axis of the title
)

fig.update_layout(barmode='overlay', 
                  xaxis_tickangle=-45, 
                   legend=dict(
                         x=0.80,
                         y=0.01,
                         bgcolor='rgba(255, 255, 255, 0)',
                         bordercolor='rgba(255, 255, 255, 0)'
                    ),
                    yaxis=dict(
                         title='Node',
                         titlefont_size=16,
                         tickfont_size=14
                     ),
                  bargap=0.30)

fig.show()