import plotly.graph_objects as go
import itertools
from pandas import *

title="What-if sensitivity analysis ('true' belief mass of 'Goal' node)"

# reading CSV file
data = read_csv("GMU_UAV_SBN.net.true.sensitivity.output.csv")
 
# converting column data to list
labels = data['NODE'].tolist()
negativeData = data['MIN'].tolist()
positiveData = data['MAX'].tolist()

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
 title_text=title,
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
                         title='Influencing nodes',
                         titlefont_size=16,
                         tickfont_size=14
                     ),
                  bargap=0.30)

fig.show()